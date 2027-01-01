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
import android.os.Build
import com.zeyad.chronoglass.data.HealthSnapshot
import com.zeyad.chronoglass.data.PacketLogEntry
import com.zeyad.chronoglass.data.SavedWatch
import com.zeyad.chronoglass.data.WatchDatabase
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

enum class ConnectionStatus {
    IDLE, SCANNING, CONNECTING, DISCOVERING, READY, RECONNECTING, ERROR
}

data class ScannedWatch(
    val address: String,
    val name: String,
    val rssi: Int,
    val model: WatchModel,
    val isLikelyHkWatch: Boolean
)

data class DiscoveredCharacteristicInfo(
    val serviceUuid: String,
    val charUuid: String,
    val canRead: Boolean,
    val canWrite: Boolean,
    val canWriteNoResponse: Boolean,
    val canNotify: Boolean,
    val canIndicate: Boolean
)

data class WatchUiState(
    val status: ConnectionStatus = ConnectionStatus.IDLE,
    val statusMessage: String = "Ready to pair HK11 / HK12 Pro Max",
    val connectedName: String? = null,
    val connectedAddress: String? = null,
    val connectedModel: WatchModel = WatchModel.HK12_PRO_MAX,
    val negotiatedMtu: Int = 23,
    val batteryPercent: Int = 0,
    val heartRateBpm: Int = 0,
    val spo2Percent: Int = 0,
    val steps: Int = 0,
    val activeWriteCharUuid: String? = null,
    val activeNotifyCharUuid: String? = null,
    val scannedDevices: List<ScannedWatch> = emptyList(),
    val discoveredCharacteristics: List<DiscoveredCharacteristicInfo> = emptyList(),
    val packetLogs: List<PacketLogEntry> = emptyList(),
    val savedWatches: List<SavedWatch> = emptyList(),
    val autoReconnectEnabled: Boolean = true
)

private sealed class GattOperation {
    data class WriteChar(val char: BluetoothGattCharacteristic, val payload: ByteArray, val note: String) : GattOperation()
    data class ReadChar(val char: BluetoothGattCharacteristic) : GattOperation()
    data class EnableNotify(val char: BluetoothGattCharacteristic) : GattOperation()
}

@SuppressLint("MissingPermission")
class BleWatchManager(
    private val context: Context,
    private val database: WatchDatabase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter

    private val _state = MutableStateFlow(
        WatchUiState(
            savedWatches = database.getSavedWatches(),
            packetLogs = database.getRecentLogs(),
            batteryPercent = database.getLatestHealth()?.battery ?: 0,
            heartRateBpm = database.getLatestHealth()?.heartRate ?: 0,
            spo2Percent = database.getLatestHealth()?.spo2 ?: 0,
            steps = database.getLatestHealth()?.steps ?: 0
        )
    )
    val state: StateFlow<WatchUiState> = _state.asStateFlow()

    private var activeGatt: BluetoothGatt? = null
    private var activeWriteChar: BluetoothGattCharacteristic? = null
    private var activeNotifyChar: BluetoothGattCharacteristic? = null
    private var isScanning = false
    private var reconnectJob: Job? = null
    private var reconnectAttempt = 0
    private var lastTargetAddress: String? = null

    private val operationQueue = ConcurrentLinkedQueue<GattOperation>()
    @Volatile private var operationInFlight = false

    private val scannedMap = linkedMapOf<String, ScannedWatch>()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: "Unnamed BLE Device"
            val upper = name.uppercase()
            val isHk = upper.contains("HK12") || upper.contains("HK11") ||
                upper.contains("HK10") || upper.contains("HK9") ||
                upper.contains("WATCH") || upper.contains("WEARFIT") || upper.contains("SIFLI")

            val item = ScannedWatch(
                address = device.address,
                name = name,
                rssi = result.rssi,
                model = WatchModel.detectFromName(name),
                isLikelyHkWatch = isHk
            )
            scannedMap[device.address] = item
            val sorted = scannedMap.values.sortedWith(
                compareByDescending<ScannedWatch> { it.isLikelyHkWatch }.thenByDescending { it.rssi }
            )
            _state.update { it.copy(scannedDevices = sorted) }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            _state.update {
                it.copy(
                    status = ConnectionStatus.ERROR,
                    statusMessage = "BLE Scan failed (code $errorCode)"
                )
            }
        }
    }

    fun startScan() {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || adapter?.isEnabled != true) {
            _state.update { it.copy(status = ConnectionStatus.ERROR, statusMessage = "Bluetooth is turned off") }
            return
        }
        scannedMap.clear()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(null, settings, scanCallback)
        isScanning = true
        _state.update {
            it.copy(
                status = ConnectionStatus.SCANNING,
                statusMessage = "Scanning for HK11 / HK12 Pro Max...",
                scannedDevices = emptyList()
            )
        }
        scope.launch {
            delay(15_000)
            if (isScanning) stopScan()
        }
    }

    fun stopScan() {
        if (!isScanning) return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        isScanning = false
        if (_state.value.status == ConnectionStatus.SCANNING) {
            _state.update { it.copy(status = ConnectionStatus.IDLE, statusMessage = "Scan complete") }
        }
    }

    fun connect(address: String, displayName: String? = null) {
        stopScan()
        reconnectJob?.cancel()
        lastTargetAddress = address
        val device = adapter?.getRemoteDevice(address) ?: return
        val resolvedName = displayName ?: device.name ?: address
        val model = WatchModel.detectFromName(resolvedName)

        disconnectInternal(clearTarget = false)

        _state.update {
            it.copy(
                status = ConnectionStatus.CONNECTING,
                statusMessage = "Connecting to $resolvedName...",
                connectedName = resolvedName,
                connectedAddress = address,
                connectedModel = model
            )
        }
        logPacket("INFO", "-", "", "Connecting to $resolvedName ($address)")

        activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        WatchConnectionService.start(context, resolvedName, address)
    }

    fun disconnect() {
        reconnectJob?.cancel()
        disconnectInternal(clearTarget = true)
        WatchConnectionService.stop(context)
        _state.update {
            it.copy(
                status = ConnectionStatus.IDLE,
                statusMessage = "Disconnected",
                activeWriteCharUuid = null,
                activeNotifyCharUuid = null
            )
        }
    }

    private fun disconnectInternal(clearTarget: Boolean) {
        if (clearTarget) lastTargetAddress = null
        operationQueue.clear()
        operationInFlight = false
        activeWriteChar = null
        activeNotifyChar = null
        runCatching {
            activeGatt?.disconnect()
            activeGatt?.close()
        }
        activeGatt = null
    }

    fun setAutoReconnect(enabled: Boolean) {
        _state.update { it.copy(autoReconnectEnabled = enabled) }
    }

    fun selectWriteCharacteristic(uuidString: String) {
        val gatt = activeGatt ?: return
        val target = gatt.services.flatMap { it.characteristics }
            .firstOrNull { it.uuid.toString().equals(uuidString, ignoreCase = true) }
        if (target != null) {
            activeWriteChar = target
            _state.update { it.copy(activeWriteCharUuid = target.uuid.toString()) }
            logPacket("INFO", target.uuid.toString(), "", "Selected active TX characteristic")
        }
    }

    fun syncTime() {
        sendCommand(WearFitProtocol.buildTimeSyncPacket(), "Sync Time")
    }

    fun findWatch() {
        sendCommand(WearFitProtocol.buildFindWatchPacket(), "Find Watch")
    }

    fun measureHeartRate() {
        sendCommand(WearFitProtocol.buildMeasureHeartRatePacket(true), "Measure HR")
    }

    fun syncHealth() {
        sendCommand(WearFitProtocol.buildSyncHealthPacket(), "Sync Health")
    }

    fun pushWeather(tempC: Int, conditionCode: Int) {
        sendCommand(WearFitProtocol.buildWeatherPacket(tempC, conditionCode), "Weather ${tempC}°C")
    }

    fun pushNotification(packageName: String, title: String, body: String) {
        val appId = WearFitProtocol.mapPackageToAppId(packageName)
        val mtuLimit = (_state.value.negotiatedMtu - 3).coerceAtLeast(20)
        val packets = WearFitProtocol.buildNotificationPackets(appId, title, body, mtuLimit)
        packets.forEachIndexed { idx, chunk ->
            sendCommand(chunk, "Notif (${idx + 1}/${packets.size}): $title")
        }
    }

    fun sendRawHex(hex: String, customCharUuid: String? = null): Boolean {
        val bytes = WearFitProtocol.parseHexString(hex) ?: return false
        val char = if (!customCharUuid.isNullOrBlank()) {
            activeGatt?.services?.flatMap { it.characteristics }
                ?.firstOrNull { it.uuid.toString().equals(customCharUuid, ignoreCase = true) }
        } else {
            activeWriteChar
        } ?: return false
        enqueue(GattOperation.WriteChar(char, bytes, "Raw Hex"))
        return true
    }

    private fun sendCommand(payload: ByteArray, note: String) {
        val char = activeWriteChar
        if (char == null) {
            logPacket("INFO", "-", WearFitProtocol.toHexString(payload), "No active TX characteristic yet")
            return
        }
        enqueue(GattOperation.WriteChar(char, payload, note))
    }

    private fun enqueue(op: GattOperation) {
        operationQueue.add(op)
        drainQueue()
    }

    private fun drainQueue() {
        if (operationInFlight) return
        val gatt = activeGatt ?: return
        val next = operationQueue.poll() ?: return
        operationInFlight = true

        when (next) {
            is GattOperation.ReadChar -> {
                if (!gatt.readCharacteristic(next.char)) {
                    operationInFlight = false
                    drainQueue()
                }
            }
            is GattOperation.WriteChar -> {
                val writeType = if ((next.char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                }
                logPacket("TX", next.char.uuid.toString(), WearFitProtocol.toHexString(next.payload), next.note)
                val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(next.char, next.payload, writeType) == BluetoothGatt.GATT_SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    next.char.writeType = writeType
                    @Suppress("DEPRECATION")
                    next.char.value = next.payload
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(next.char)
                }
                if (!ok) {
                    operationInFlight = false
                    drainQueue()
                }
            }
            is GattOperation.EnableNotify -> {
                gatt.setCharacteristicNotification(next.char, true)
                val cccd = next.char.getDescriptor(KnownGattUuids.CCCD)
                if (cccd == null) {
                    operationInFlight = false
                    drainQueue()
                    return
                }
                val value = if ((next.char.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                }
                val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(cccd, value) == BluetoothGatt.GATT_SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = value
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(cccd)
                }
                if (!ok) {
                    operationInFlight = false
                    drainQueue()
                }
            }
        }
    }

    private fun finishOperation() {
        operationInFlight = false
        drainQueue()
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                reconnectAttempt = 0
                _state.update {
                    it.copy(
                        status = ConnectionStatus.DISCOVERING,
                        statusMessage = "Connected! Negotiating MTU & discovering GATT..."
                    )
                }
                logPacket("INFO", "-", "", "GATT Connected -> Requesting MTU 512")
                if (!gatt.requestMtu(512)) {
                    gatt.discoverServices()
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                logPacket("INFO", "-", "", "GATT Disconnected (status=$status)")
                operationQueue.clear()
                operationInFlight = false
                if (_state.value.autoReconnectEnabled && lastTargetAddress != null) {
                    scheduleReconnect()
                } else {
                    _state.update {
                        it.copy(status = ConnectionStatus.IDLE, statusMessage = "Disconnected")
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            _state.update { it.copy(negotiatedMtu = mtu) }
            logPacket("INFO", "-", "", "MTU negotiated: $mtu bytes (status=$status)")
            gatt.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.update { it.copy(status = ConnectionStatus.ERROR, statusMessage = "Service discovery failed ($status)") }
                return
            }

            val discovered = mutableListOf<DiscoveredCharacteristicInfo>()
            var bestWrite: BluetoothGattCharacteristic? = null
            var bestNotify: BluetoothGattCharacteristic? = null
            var batteryChar: BluetoothGattCharacteristic? = null

            for (service in gatt.services) {
                val sUuid = service.uuid.toString().lowercase()
                for (c in service.characteristics) {
                    val cUuid = c.uuid.toString().lowercase()
                    val props = c.properties
                    val canRead = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                    val canWrite = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                    val canWriteNR = (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                    val canNotify = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                    val canIndicate = (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0

                    discovered.add(
                        DiscoveredCharacteristicInfo(
                            serviceUuid = service.uuid.toString(),
                            charUuid = c.uuid.toString(),
                            canRead = canRead,
                            canWrite = canWrite,
                            canWriteNoResponse = canWriteNR,
                            canNotify = canNotify,
                            canIndicate = canIndicate
                        )
                    )

                    if (c.uuid == KnownGattUuids.BATTERY_LEVEL_CHAR) batteryChar = c

                    // Priority 1: Exact Nordic UART or WearFit 33F3/33F4
                    if (c.uuid == KnownGattUuids.NORDIC_UART_WRITE || cUuid.contains(KnownGattUuids.WEARFIT_VENDOR_WRITE_SHORT)) {
                        bestWrite = c
                    }
                    if (c.uuid == KnownGattUuids.NORDIC_UART_NOTIFY || cUuid.contains(KnownGattUuids.WEARFIT_VENDOR_NOTIFY_SHORT)) {
                        bestNotify = c
                    }
                    // Priority 2: Any writable / notifiable characteristic under vendor service
                    val isVendorService = sUuid.contains(KnownGattUuids.VENDOR_FEE7_SHORT) ||
                        sUuid.contains(KnownGattUuids.VENDOR_FFF0_SHORT) ||
                        sUuid.contains(KnownGattUuids.VENDOR_0001_SHORT) ||
                        !sUuid.startsWith("000018")
                    if (isVendorService && bestWrite == null && (canWrite || canWriteNR)) {
                        bestWrite = c
                    }
                    if (isVendorService && bestNotify == null && (canNotify || canIndicate)) {
                        bestNotify = c
                    }
                }
            }

            activeWriteChar = bestWrite
            activeNotifyChar = bestNotify

            val addr = gatt.device.address
            val name = _state.value.connectedName ?: gatt.device.name ?: addr
            database.upsertWatch(
                SavedWatch(
                    address = addr,
                    name = name,
                    modelTag = _state.value.connectedModel.displayName,
                    writeCharUuid = bestWrite?.uuid?.toString(),
                    notifyCharUuid = bestNotify?.uuid?.toString(),
                    lastConnectedMs = System.currentTimeMillis()
                )
            )

            _state.update {
                it.copy(
                    status = ConnectionStatus.READY,
                    statusMessage = "Connected • ${discovered.size} GATT chars mapped",
                    discoveredCharacteristics = discovered,
                    activeWriteCharUuid = bestWrite?.uuid?.toString(),
                    activeNotifyCharUuid = bestNotify?.uuid?.toString(),
                    savedWatches = database.getSavedWatches()
                )
            }

            logPacket(
                "INFO",
                "-",
                "",
                "Mapped ${discovered.size} chars | TX=${bestWrite?.uuid?.toString()?.take(8)} | RX=${bestNotify?.uuid?.toString()?.take(8)}"
            )

            // Subscribe to notify channel & read battery + sync time automatically
            bestNotify?.let { enqueue(GattOperation.EnableNotify(it)) }
            batteryChar?.let {
                enqueue(GattOperation.ReadChar(it))
                if ((it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                    enqueue(GattOperation.EnableNotify(it))
                }
            }
            syncTime()
        }

        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            finishOperation()
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            logPacket("INFO", descriptor.characteristic.uuid.toString(), "", "CCCD Notify enabled (status=$status)")
            finishOperation()
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            @Suppress("DEPRECATION")
            handleIncoming(characteristic.uuid, characteristic.value ?: byteArrayOf())
            finishOperation()
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            handleIncoming(characteristic.uuid, value)
            finishOperation()
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            handleIncoming(characteristic.uuid, characteristic.value ?: byteArrayOf())
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncoming(characteristic.uuid, value)
        }
    }

    private fun handleIncoming(uuid: UUID, bytes: ByteArray) {
        val hex = WearFitProtocol.toHexString(bytes)
        val parsed = WearFitProtocol.parseIncomingPacket(uuid.toString(), bytes)
        logPacket("RX", uuid.toString(), hex, parsed.note ?: "RX")

        _state.update { cur ->
            val newBat = parsed.batteryPercent ?: cur.batteryPercent
            val newHr = parsed.heartRateBpm ?: cur.heartRateBpm
            val newSpo2 = parsed.spo2Percent ?: cur.spo2Percent
            val newSteps = parsed.steps ?: cur.steps
            if (parsed.batteryPercent != null || parsed.heartRateBpm != null || parsed.steps != null) {
                cur.connectedAddress?.let { addr ->
                    database.insertHealthSnapshot(
                        HealthSnapshot(
                            watchAddress = addr,
                            steps = newSteps,
                            heartRate = newHr,
                            spo2 = newSpo2,
                            battery = newBat
                        )
                    )
                }
            }
            cur.copy(
                batteryPercent = newBat,
                heartRateBpm = newHr,
                spo2Percent = newSpo2,
                steps = newSteps
            )
        }
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        val target = lastTargetAddress ?: return
        val backoffSeconds = listOf(2L, 4L, 8L, 15L, 30L)[reconnectAttempt.coerceAtMost(4)]
        reconnectAttempt++
        _state.update {
            it.copy(
                status = ConnectionStatus.RECONNECTING,
                statusMessage = "Reconnecting in ${backoffSeconds}s (attempt #$reconnectAttempt)..."
            )
        }
        reconnectJob = scope.launch {
            delay(backoffSeconds * 1000)
            connect(target, _state.value.connectedName)
        }
    }

    fun exportDiagnosticsReport(): String {
        val s = _state.value
        return buildString {
            appendLine("=== ChronoGlass HK Watch BLE Diagnostics ===")
            appendLine("Watch: ${s.connectedName} (${s.connectedAddress}) [${s.connectedModel.displayName}]")
            appendLine("MTU: ${s.negotiatedMtu} | TX: ${s.activeWriteCharUuid} | RX: ${s.activeNotifyCharUuid}")
            appendLine()
            appendLine("--- Discovered GATT Characteristics (${s.discoveredCharacteristics.size}) ---")
            s.discoveredCharacteristics.forEach { c ->
                val flags = buildList {
                    if (c.canRead) add("R")
                    if (c.canWrite) add("W")
                    if (c.canWriteNoResponse) add("WNR")
                    if (c.canNotify) add("N")
                    if (c.canIndicate) add("I")
                }.joinToString(",")
                appendLine("SVC=${c.serviceUuid} | CHR=${c.charUuid} [$flags]")
            }
            appendLine()
            appendLine("--- Recent Packet Logs (${s.packetLogs.size}) ---")
            s.packetLogs.take(60).forEach { log ->
                appendLine("[${log.direction}] ${log.charUuid.take(8)} | ${log.hexPayload} | ${log.note}")
            }
        }
    }

    fun clearLogs() {
        database.clearLogs()
        _state.update { it.copy(packetLogs = emptyList()) }
    }

    private fun logPacket(direction: String, charUuid: String, hex: String, note: String) {
        val entry = PacketLogEntry(
            direction = direction,
            charUuid = charUuid,
            hexPayload = hex,
            note = note
        )
        database.insertPacketLog(entry)
        _state.update { it.copy(packetLogs = listOf(entry) + it.packetLogs.take(119)) }
    }
}
