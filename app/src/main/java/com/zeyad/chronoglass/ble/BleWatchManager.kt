package com.zeyad.chronoglass.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import com.zeyad.chronoglass.data.FavoriteContact
import com.zeyad.chronoglass.data.HealthSnapshot
import com.zeyad.chronoglass.data.PacketLogEntry
import com.zeyad.chronoglass.data.QrCardItem
import com.zeyad.chronoglass.data.SavedWatch
import com.zeyad.chronoglass.data.WatchAlarm
import com.zeyad.chronoglass.data.WatchDatabase
import com.zeyad.chronoglass.data.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue

enum class ConnectionStatus { IDLE, SCANNING, CONNECTING, DISCOVERING, READY, RECONNECTING, ERROR }

data class ScannedWatch(val address: String, val name: String, val rssi: Int, val model: WatchModel, val isHkWearFit: Boolean)

data class DiscoveredCharacteristicInfo(
    val serviceUuid: String, val charUuid: String,
    val canRead: Boolean, val canWrite: Boolean, val canWriteNoResponse: Boolean, val canNotify: Boolean, val canIndicate: Boolean
)

data class WatchUiState(
    val status: ConnectionStatus = ConnectionStatus.IDLE,
    val statusMessage: String = "اضغط بحث للربط مع HK11 / HK12 Pro Max",
    val connectedName: String? = null,
    val connectedAddress: String? = null,
    val connectedModel: WatchModel = WatchModel.HK11_PRO_MAX,
    val firmwareVersion: String = "SF32LB525",
    val negotiatedMtu: Int = 23,
    val batteryPercent: Int = 0,
    val steps: Int = 0,
    val calories: Int = 0,
    val heartRateBpm: Int = 0,
    val spo2Percent: Int = 0,
    val bpSystolic: Int = 0,
    val bpDiastolic: Int = 0,
    val weatherTempC: Int? = null,
    val weatherDesc: String = "--",
    val raiseToWake: Boolean = true,
    val is24HourFormat: Boolean = true,
    val sedentaryReminder: Boolean = false,
    val drinkWaterReminder: Boolean = false,
    val dndEnabled: Boolean = false,
    val callerIdEnabled: Boolean = true,
    val autoSyncEnabled: Boolean = true,
    val autoReconnectEnabled: Boolean = true,
    val watchfaceUploadProgress: Float? = null,
    val watchfaceStatus: String = "اختر خلفية أو صورة وخصّص مكان الساعة ولونها",
    val activeWriteCharUuid: String? = null,
    val activeNotifyCharUuid: String? = null,
    val scannedDevices: List<ScannedWatch> = emptyList(),
    val discoveredCharacteristics: List<DiscoveredCharacteristicInfo> = emptyList(),
    val packetLogs: List<PacketLogEntry> = emptyList(),
    val savedWatches: List<SavedWatch> = emptyList(),
    val alarms: List<WatchAlarm> = emptyList(),
    val favoriteContacts: List<FavoriteContact> = emptyList(),
    val qrCards: List<QrCardItem> = emptyList()
)

private sealed class GattOperation {
    data class WriteChar(val char: BluetoothGattCharacteristic, val payload: ByteArray, val note: String) : GattOperation()
    data class ReadChar(val char: BluetoothGattCharacteristic) : GattOperation()
    data class EnableNotify(val char: BluetoothGattCharacteristic) : GattOperation()
}

@SuppressLint("MissingPermission")
class BleWatchManager(private val context: Context, private val database: WatchDatabase) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter

    private val _state = MutableStateFlow(
        run {
            val h = database.getLatestHealth()
            WatchUiState(
                savedWatches = database.getSavedWatches(),
                packetLogs = database.getRecentLogs(),
                alarms = database.getAlarms(),
                favoriteContacts = database.getFavoriteContacts(),
                qrCards = database.getQrCards(),
                batteryPercent = h?.battery ?: 0,
                steps = h?.steps?.takeIf { it in 0..150_000 } ?: 0,
                calories = h?.calories ?: 0,
                heartRateBpm = h?.heartRate ?: 0,
                spo2Percent = h?.spo2 ?: 0,
                bpSystolic = h?.bpSystolic ?: 0,
                bpDiastolic = h?.bpDiastolic ?: 0,
                callerIdEnabled = database.getPref("caller_id", "1") == "1",
                autoSyncEnabled = database.getPref("auto_sync", "1") == "1",
                autoReconnectEnabled = database.getPref("auto_reconnect", "1") == "1"
            )
        }
    )
    val state: StateFlow<WatchUiState> = _state.asStateFlow()

    private var activeGatt: BluetoothGatt? = null
    private var activeWriteChar: BluetoothGattCharacteristic? = null
    private var activeNotifyChar: BluetoothGattCharacteristic? = null
    private var isScanning = false
    private var reconnectJob: Job? = null
    private var autoSyncJob: Job? = null
    private var reconnectAttempt = 0
    private var lastTargetAddress: String? = null
    private val operationQueue = ConcurrentLinkedQueue<GattOperation>()
    @Volatile private var operationInFlight = false
    private val scannedMap = linkedMapOf<String, ScannedWatch>()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: return
            if (name.isBlank()) return
            val isHk = WatchModel.isLikelyWearFitWatch(name)
            scannedMap[device.address] = ScannedWatch(device.address, name, result.rssi, WatchModel.detectFromName(name), isHk)
            val sorted = scannedMap.values.sortedWith(compareByDescending<ScannedWatch> { it.isHkWearFit }.thenByDescending { it.rssi })
            _state.update { it.copy(scannedDevices = sorted) }
        }
        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            _state.update { it.copy(status = ConnectionStatus.ERROR, statusMessage = "BLE Scan failed ($errorCode)") }
        }
    }

    fun startScan() {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || adapter?.isEnabled != true) {
            _state.update { it.copy(status = ConnectionStatus.ERROR, statusMessage = "شغّل البلوتوث أولاً") }
            return
        }
        scannedMap.clear()
        scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback)
        isScanning = true
        _state.update { it.copy(status = ConnectionStatus.SCANNING, statusMessage = "جاري البحث عن HK11 / HK12...", scannedDevices = emptyList()) }
        scope.launch { delay(15_000); if (isScanning) stopScan() }
    }

    fun stopScan() {
        if (!isScanning) return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        isScanning = false
        if (_state.value.status == ConnectionStatus.SCANNING) _state.update { it.copy(status = ConnectionStatus.IDLE, statusMessage = "انتهى البحث") }
    }

    fun connect(address: String, displayName: String? = null) {
        stopScan(); reconnectJob?.cancel(); lastTargetAddress = address
        val device = adapter?.getRemoteDevice(address) ?: return
        val resolvedName = displayName ?: device.name ?: address
        disconnectInternal(false)
        _state.update {
            it.copy(status = ConnectionStatus.CONNECTING, statusMessage = "جاري الربط مع $resolvedName...", connectedName = resolvedName, connectedAddress = address, connectedModel = WatchModel.detectFromName(resolvedName))
        }
        logPacket("INFO", "-", "", "Connecting to $resolvedName ($address)")
        activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        WatchConnectionService.start(context, resolvedName, address)
    }

    fun disconnect() {
        reconnectJob?.cancel(); autoSyncJob?.cancel(); disconnectInternal(true); WatchConnectionService.stop(context)
        _state.update { it.copy(status = ConnectionStatus.IDLE, statusMessage = "غير متصل", activeWriteCharUuid = null, activeNotifyCharUuid = null) }
    }

    private fun disconnectInternal(clearTarget: Boolean) {
        if (clearTarget) lastTargetAddress = null
        operationQueue.clear(); operationInFlight = false; activeWriteChar = null; activeNotifyChar = null
        runCatching { activeGatt?.disconnect(); activeGatt?.close() }
        activeGatt = null
    }

    fun setAutoReconnect(enabled: Boolean) { database.setPref("auto_reconnect", if (enabled) "1" else "0"); _state.update { it.copy(autoReconnectEnabled = enabled) } }
    fun setCallerIdEnabled(enabled: Boolean) { database.setPref("caller_id", if (enabled) "1" else "0"); _state.update { it.copy(callerIdEnabled = enabled) } }
    fun setAutoSyncEnabled(enabled: Boolean) {
        database.setPref("auto_sync", if (enabled) "1" else "0")
        _state.update { it.copy(autoSyncEnabled = enabled) }
        if (enabled && _state.value.status == ConnectionStatus.READY) startPeriodicAutoSync() else autoSyncJob?.cancel()
    }

    private fun startPeriodicAutoSync() {
        autoSyncJob?.cancel()
        if (!_state.value.autoSyncEnabled) return
        autoSyncJob = scope.launch {
            while (_state.value.status == ConnectionStatus.READY && _state.value.autoSyncEnabled) {
                delay(15 * 60_000L)
                if (_state.value.status == ConnectionStatus.READY) {
                    syncTime(); requestBattery(); syncHealth(); syncWeatherNow()
                }
            }
        }
    }

    fun syncTime() = sendCommand(WearFitProtocol.buildTimeSyncPacket(), "Sync Time")
    fun requestBattery() = sendCommand(WearFitProtocol.buildRequestBatteryPacket(), "Request Battery")
    fun syncHealth() = sendCommand(WearFitProtocol.buildSyncHealthPacket(), "Sync Steps & Health")
    fun findWatch() = sendCommand(WearFitProtocol.buildFindWatchPacket(), "Find Watch")
    fun measureHeartRate() = sendCommand(WearFitProtocol.buildMeasureHeartRatePacket(true), "Measure HR")
    fun measureSpo2() = sendCommand(WearFitProtocol.buildMeasureSpo2Packet(true), "Measure SpO2")
    fun measureBloodPressure() = sendCommand(WearFitProtocol.buildMeasureBloodPressurePacket(true), "Measure BP")
    fun enterRemoteCamera(enter: Boolean) = sendCommand(WearFitProtocol.buildCameraModePacket(enter), if (enter) "Camera Open" else "Camera Close")
    fun setRaiseToWake(enabled: Boolean) { _state.update { it.copy(raiseToWake = enabled) }; sendCommand(WearFitProtocol.buildRaiseToWakePacket(enabled), "Raise-to-Wake=$enabled") }
    fun set24HourFormat(is24h: Boolean) { _state.update { it.copy(is24HourFormat = is24h) }; sendCommand(WearFitProtocol.buildTimeFormatPacket(is24h), if (is24h) "24h" else "12h") }
    fun setSedentaryReminder(enabled: Boolean) { _state.update { it.copy(sedentaryReminder = enabled) }; sendCommand(WearFitProtocol.buildSedentaryReminderPacket(enabled), "Sedentary=$enabled") }
    fun setDrinkWaterReminder(enabled: Boolean) { _state.update { it.copy(drinkWaterReminder = enabled) }; sendCommand(WearFitProtocol.buildDrinkWaterPacket(enabled), "DrinkWater=$enabled") }
    fun setDnd(enabled: Boolean) { _state.update { it.copy(dndEnabled = enabled) }; sendCommand(WearFitProtocol.buildDndPacket(enabled), "DND=$enabled") }

    fun dispatchMediaKey(keyCode: Int) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }

    fun updateAlarm(alarm: WatchAlarm) {
        database.updateAlarm(alarm)
        _state.update { it.copy(alarms = database.getAlarms()) }
        sendCommand(WearFitProtocol.buildAlarmPacket(alarm.id, alarm.enabled, alarm.hour, alarm.minute), "Alarm #${alarm.id} ${alarm.hour}:${alarm.minute}")
    }

    fun addAndPushContact(name: String, phone: String) {
        database.addFavoriteContact(name, phone)
        _state.update { it.copy(favoriteContacts = database.getFavoriteContacts()) }
        val mtu = (_state.value.negotiatedMtu - 3).coerceAtLeast(20)
        WearFitProtocol.buildContactPushPackets(name, phone, mtu).forEachIndexed { idx, chunk -> sendCommand(chunk, "Contact $name (${idx + 1})") }
    }

    fun removeFavoriteContact(id: Long) {
        database.deleteFavoriteContact(id)
        _state.update { it.copy(favoriteContacts = database.getFavoriteContacts()) }
    }

    fun addQrCard(title: String, content: String) {
        database.addQrCard(title, content)
        _state.update { it.copy(qrCards = database.getQrCards()) }
    }

    fun removeQrCard(id: Long) {
        database.deleteQrCard(id)
        _state.update { it.copy(qrCards = database.getQrCards()) }
    }

    fun syncWeatherNow() {
        scope.launch {
            WeatherRepository.fetchCurrentWeather().fold(
                onSuccess = { w ->
                    _state.update { it.copy(weatherTempC = w.temperatureC, weatherDesc = w.description) }
                    sendCommand(WearFitProtocol.buildWeatherPacket(w.temperatureC, w.conditionCode), "Weather ${w.temperatureC}°C")
                },
                onFailure = { _state.update { it.copy(weatherDesc = "Offline") } }
            )
        }
    }

    fun pushNotification(packageName: String, title: String, body: String) {
        val appId = WearFitProtocol.mapPackageToAppId(packageName)
        val mtuLimit = (_state.value.negotiatedMtu - 3).coerceAtLeast(20)
        WearFitProtocol.buildNotificationPackets(appId, title, body, mtuLimit).forEachIndexed { idx, chunk -> sendCommand(chunk, "Alert ${idx + 1}: $title") }
    }

    fun pushIncomingCallAlert(callerName: String, callerNumber: String) {
        val mtuLimit = (_state.value.negotiatedMtu - 3).coerceAtLeast(20)
        WearFitProtocol.buildNotificationPackets(WearFitProtocol.APP_CALL, callerName, callerNumber, mtuLimit)
            .forEachIndexed { idx, chunk -> sendCommand(chunk, "Call ID ${idx + 1}: $callerName") }
    }

    fun uploadCustomWatchface(bitmap: Bitmap) {
        if (activeWriteChar == null) { _state.update { it.copy(watchfaceStatus = "اربط الساعة أولاً قبل إرسال الخلفية") }; return }
        scope.launch {
            _state.update { it.copy(watchfaceUploadProgress = 0.02f, watchfaceStatus = "جاري تجهيز الخلفية RGB565...") }
            val rgb565 = WearFitProtocol.convertBitmapToRgb565(bitmap, 240, 284)
            sendCommand(WearFitProtocol.buildWatchfaceHeaderPacket(rgb565.size, 240, 284), "Watchface Header (${rgb565.size} B)")
            val chunkSize = (_state.value.negotiatedMtu - 3).coerceIn(20, 480)
            val totalChunks = (rgb565.size + chunkSize - 1) / chunkSize
            var offset = 0; var sent = 0
            while (offset < rgb565.size) {
                val end = (offset + chunkSize).coerceAtMost(rgb565.size)
                val slice = rgb565.copyOfRange(offset, end)
                activeWriteChar?.let { enqueue(GattOperation.WriteChar(it, slice, "Dial Chunk ${sent + 1}/$totalChunks")) }
                offset = end; sent++
                if (sent % 10 == 0 || sent == totalChunks) {
                    _state.update { it.copy(watchfaceUploadProgress = sent.toFloat() / totalChunks.toFloat(), watchfaceStatus = "جاري الإرسال ${(sent * 100) / totalChunks}%...") }
                    delay(18)
                }
            }
            _state.update { it.copy(watchfaceUploadProgress = null, watchfaceStatus = "تم إرسال الحزم ($totalChunks جزء) • ملاحظة: فيرموير SiFli يحتاج ملف eZIP") }
        }
    }

    fun sendRawHex(hex: String): Boolean {
        val bytes = WearFitProtocol.parseHexString(hex) ?: return false
        val char = activeWriteChar ?: return false
        enqueue(GattOperation.WriteChar(char, bytes, "Raw Hex"))
        return true
    }

    private fun sendCommand(payload: ByteArray, note: String) { val char = activeWriteChar ?: return; enqueue(GattOperation.WriteChar(char, payload, note)) }
    private fun enqueue(op: GattOperation) { operationQueue.add(op); drainQueue() }

    private fun drainQueue() {
        if (operationInFlight) return
        val gatt = activeGatt ?: return
        val next = operationQueue.poll() ?: return
        operationInFlight = true
        when (next) {
            is GattOperation.ReadChar -> if (!gatt.readCharacteristic(next.char)) { operationInFlight = false; drainQueue() }
            is GattOperation.WriteChar -> {
                val writeType = if ((next.char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                if (!next.note.startsWith("Dial Chunk")) logPacket("TX", next.char.uuid.toString(), WearFitProtocol.toHexString(next.payload), next.note)
                val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) gatt.writeCharacteristic(next.char, next.payload, writeType) == BluetoothGatt.GATT_SUCCESS
                else { @Suppress("DEPRECATION") next.char.writeType = writeType; @Suppress("DEPRECATION") next.char.value = next.payload; @Suppress("DEPRECATION") gatt.writeCharacteristic(next.char) }
                if (!ok) { operationInFlight = false; drainQueue() }
            }
            is GattOperation.EnableNotify -> {
                gatt.setCharacteristicNotification(next.char, true)
                val cccd = next.char.getDescriptor(KnownGattUuids.CCCD)
                if (cccd == null) { operationInFlight = false; drainQueue(); return }
                val value = if ((next.char.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) gatt.writeDescriptor(cccd, value) == BluetoothGatt.GATT_SUCCESS
                else { @Suppress("DEPRECATION") cccd.value = value; @Suppress("DEPRECATION") gatt.writeDescriptor(cccd) }
                if (!ok) { operationInFlight = false; drainQueue() }
            }
        }
    }

    private fun finishOperation() { operationInFlight = false; drainQueue() }

    private fun triggerFindPhoneAlert() {
        scope.launch(Dispatchers.Main) {
            runCatching {
                val ringtone = RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
                ringtone?.play()
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
                else { @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator }
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 400), -1))
                delay(4500); ringtone?.stop()
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                reconnectAttempt = 0
                _state.update { it.copy(status = ConnectionStatus.DISCOVERING, statusMessage = "متصل • جاري التهيئة...") }
                if (!gatt.requestMtu(512)) gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                operationQueue.clear(); operationInFlight = false; autoSyncJob?.cancel()
                if (_state.value.autoReconnectEnabled && lastTargetAddress != null) scheduleReconnect()
                else _state.update { it.copy(status = ConnectionStatus.IDLE, statusMessage = "انقطع الاتصال") }
            }
        }
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) { _state.update { it.copy(negotiatedMtu = mtu) }; gatt.discoverServices() }
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) { _state.update { it.copy(status = ConnectionStatus.ERROR, statusMessage = "Discovery failed ($status)") }; return }
            val discovered = mutableListOf<DiscoveredCharacteristicInfo>()
            var bestWrite: BluetoothGattCharacteristic? = null; var bestNotify: BluetoothGattCharacteristic? = null; var batteryChar: BluetoothGattCharacteristic? = null
            for (service in gatt.services) {
                val sUuid = service.uuid.toString().lowercase()
                for (c in service.characteristics) {
                    val cUuid = c.uuid.toString().lowercase(); val props = c.properties
                    val canRead = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                    val canWrite = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                    val canWriteNR = (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                    val canNotify = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                    val canIndicate = (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                    discovered.add(DiscoveredCharacteristicInfo(service.uuid.toString(), c.uuid.toString(), canRead, canWrite, canWriteNR, canNotify, canIndicate))
                    if (c.uuid == KnownGattUuids.BATTERY_LEVEL_CHAR) batteryChar = c
                    if (c.uuid == KnownGattUuids.NORDIC_UART_WRITE || cUuid.contains(KnownGattUuids.WEARFIT_VENDOR_WRITE_SHORT)) bestWrite = c
                    if (c.uuid == KnownGattUuids.NORDIC_UART_NOTIFY || cUuid.contains(KnownGattUuids.WEARFIT_VENDOR_NOTIFY_SHORT)) bestNotify = c
                    if (!sUuid.startsWith("000018")) {
                        if (bestWrite == null && (canWrite || canWriteNR)) bestWrite = c
                        if (bestNotify == null && (canNotify || canIndicate)) bestNotify = c
                    }
                }
            }
            activeWriteChar = bestWrite; activeNotifyChar = bestNotify
            val addr = gatt.device.address; val name = _state.value.connectedName ?: gatt.device.name ?: addr
            database.upsertWatch(SavedWatch(addr, name, _state.value.connectedModel.displayName, bestWrite?.uuid?.toString(), bestNotify?.uuid?.toString(), System.currentTimeMillis()))
            _state.update { it.copy(status = ConnectionStatus.READY, statusMessage = "متصل • جاهز", discoveredCharacteristics = discovered, activeWriteCharUuid = bestWrite?.uuid?.toString(), activeNotifyCharUuid = bestNotify?.uuid?.toString(), savedWatches = database.getSavedWatches()) }
            bestNotify?.let { enqueue(GattOperation.EnableNotify(it)) }
            batteryChar?.let { enqueue(GattOperation.ReadChar(it)) }
            syncTime(); requestBattery(); syncHealth(); syncWeatherNow()
            startPeriodicAutoSync()
        }
        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) { finishOperation() }
        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) { finishOperation() }
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) { @Suppress("DEPRECATION") handleIncoming(characteristic.uuid, characteristic.value ?: byteArrayOf()); finishOperation() }
        override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, status: Int) { handleIncoming(characteristic.uuid, value); finishOperation() }
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) { @Suppress("DEPRECATION") handleIncoming(characteristic.uuid, characteristic.value ?: byteArrayOf()) }
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) { handleIncoming(characteristic.uuid, value) }
    }

    private fun handleIncoming(uuid: UUID, bytes: ByteArray) {
        val hex = WearFitProtocol.toHexString(bytes)
        val parsed = WearFitProtocol.parseIncomingPacket(uuid.toString(), bytes)
        logPacket("RX", uuid.toString(), hex, parsed.note ?: "RX")
        if (parsed.findPhoneTriggered) triggerFindPhoneAlert()
        _state.update { cur ->
            val newBat = parsed.batteryPercent ?: cur.batteryPercent
            val newHr = parsed.heartRateBpm ?: cur.heartRateBpm
            val newSpo2 = parsed.spo2Percent ?: cur.spo2Percent
            val newSteps = parsed.steps ?: cur.steps
            val newKcal = parsed.calories ?: cur.calories
            val newSys = parsed.bpSystolic ?: cur.bpSystolic
            val newDia = parsed.bpDiastolic ?: cur.bpDiastolic
            val newFw = parsed.firmwareVersion ?: cur.firmwareVersion
            if (parsed.batteryPercent != null || parsed.heartRateBpm != null || parsed.steps != null || parsed.spo2Percent != null) {
                cur.connectedAddress?.let { addr -> database.insertHealthSnapshot(HealthSnapshot(watchAddress = addr, steps = newSteps, calories = newKcal, heartRate = newHr, spo2 = newSpo2, bpSystolic = newSys, bpDiastolic = newDia, battery = newBat)) }
            }
            cur.copy(batteryPercent = newBat, steps = newSteps, calories = newKcal, heartRateBpm = newHr, spo2Percent = newSpo2, bpSystolic = newSys, bpDiastolic = newDia, firmwareVersion = newFw)
        }
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel(); val target = lastTargetAddress ?: return
        val backoff = listOf(2L, 4L, 8L, 15L, 30L)[reconnectAttempt.coerceAtMost(4)]; reconnectAttempt++
        _state.update { it.copy(status = ConnectionStatus.RECONNECTING, statusMessage = "إعادة الاتصال خلال ${backoff}ث...") }
        reconnectJob = scope.launch { delay(backoff * 1000); connect(target, _state.value.connectedName) }
    }

    fun exportDiagnosticsReport(): String {
        val s = _state.value
        return buildString {
            appendLine("=== ChronoGlass v3.0 BLE Diagnostics ===")
            appendLine("Watch: ${s.connectedName} (${s.connectedAddress}) FW=${s.firmwareVersion} MTU=${s.negotiatedMtu}")
            appendLine("TX=${s.activeWriteCharUuid} | RX=${s.activeNotifyCharUuid}")
            s.discoveredCharacteristics.forEach { appendLine("SVC=${it.serviceUuid} | CHR=${it.charUuid}") }
            s.packetLogs.take(50).forEach { appendLine("[${it.direction}] ${it.charUuid.take(8)} | ${it.hexPayload} | ${it.note}") }
        }
    }

    fun clearLogs() { database.clearLogs(); _state.update { it.copy(packetLogs = emptyList()) } }
    private fun logPacket(direction: String, charUuid: String, hex: String, note: String) {
        val entry = PacketLogEntry(direction = direction, charUuid = charUuid, hexPayload = hex, note = note)
        database.insertPacketLog(entry)
        _state.update { it.copy(packetLogs = listOf(entry) + it.packetLogs.take(119)) }
    }
}
