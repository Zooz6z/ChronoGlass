package com.zeyad.chronoglass.ble

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.util.Calendar

object WearFitProtocol {
    const val APP_CALL: Byte = 0x01
    const val APP_SMS: Byte = 0x03
    const val APP_GMAIL: Byte = 0x07
    const val APP_FACEBOOK: Byte = 0x08
    const val APP_TWITTER: Byte = 0x09
    const val APP_WHATSAPP: Byte = 0x0A
    const val APP_INSTAGRAM: Byte = 0x0C
    const val APP_GENERIC: Byte = 0x0E
    const val APP_TELEGRAM: Byte = 0x16

    fun mapPackageToAppId(packageName: String): Byte = when {
        packageName.contains("whatsapp", ignoreCase = true) -> APP_WHATSAPP
        packageName.contains("telegram", ignoreCase = true) -> APP_TELEGRAM
        packageName.contains("instagram", ignoreCase = true) -> APP_INSTAGRAM
        packageName.contains("facebook", ignoreCase = true) || packageName.contains("orca", ignoreCase = true) -> APP_FACEBOOK
        packageName.contains("twitter", ignoreCase = true) || packageName.contains("x.android", ignoreCase = true) -> APP_TWITTER
        packageName.contains("gm", ignoreCase = true) || packageName.contains("mail", ignoreCase = true) -> APP_GMAIL
        packageName.contains("messaging", ignoreCase = true) || packageName.contains("mms", ignoreCase = true) -> APP_SMS
        packageName.contains("dialer", ignoreCase = true) || packageName.contains("telecom", ignoreCase = true) || packageName.contains("incallui", ignoreCase = true) -> APP_CALL
        else -> APP_GENERIC
    }

    fun buildFrame(cmd: Byte, subCmd: Byte = 0x80.toByte(), payload: ByteArray = byteArrayOf()): ByteArray {
        val bodyLength = 3 + payload.size
        val frame = ByteArray(3 + bodyLength)
        frame[0] = 0xAB.toByte()
        frame[1] = 0x00
        frame[2] = (bodyLength and 0xFF).toByte()
        frame[3] = 0xFF.toByte()
        frame[4] = cmd
        frame[5] = subCmd
        payload.copyInto(frame, destinationOffset = 6)
        return frame
    }

    fun buildTimeSyncPacket(calendar: Calendar = Calendar.getInstance()): ByteArray {
        val year = calendar.get(Calendar.YEAR)
        val payload = byteArrayOf(
            ((year shr 8) and 0xFF).toByte(),
            (year and 0xFF).toByte(),
            (calendar.get(Calendar.MONTH) + 1).toByte(),
            calendar.get(Calendar.DAY_OF_MONTH).toByte(),
            calendar.get(Calendar.HOUR_OF_DAY).toByte(),
            calendar.get(Calendar.MINUTE).toByte(),
            calendar.get(Calendar.SECOND).toByte()
        )
        return buildFrame(0x93.toByte(), 0x80.toByte(), payload)
    }

    fun buildRequestBatteryPacket(): ByteArray = buildFrame(0x91.toByte(), 0x80.toByte())
    fun buildSyncHealthPacket(): ByteArray = buildFrame(0x51.toByte(), 0x80.toByte())
    fun buildFindWatchPacket(): ByteArray = buildFrame(0x71.toByte(), 0x80.toByte())
    fun buildMeasureHeartRatePacket(start: Boolean = true): ByteArray = buildFrame(0x31.toByte(), 0x0A.toByte(), byteArrayOf(if (start) 0x01 else 0x00))
    fun buildMeasureSpo2Packet(start: Boolean = true): ByteArray = buildFrame(0x31.toByte(), 0x12.toByte(), byteArrayOf(if (start) 0x01 else 0x00))
    fun buildMeasureBloodPressurePacket(start: Boolean = true): ByteArray = buildFrame(0x31.toByte(), 0x22.toByte(), byteArrayOf(if (start) 0x01 else 0x00))
    fun buildRaiseToWakePacket(enabled: Boolean): ByteArray = buildFrame(0x77.toByte(), 0x80.toByte(), byteArrayOf(if (enabled) 0x01 else 0x00))
    fun buildTimeFormatPacket(is24Hour: Boolean): ByteArray = buildFrame(0x7C.toByte(), 0x80.toByte(), byteArrayOf(if (is24Hour) 0x00 else 0x01))
    fun buildSedentaryReminderPacket(enabled: Boolean, startHour: Int = 9, endHour: Int = 21, intervalMin: Int = 60): ByteArray =
        buildFrame(0x75.toByte(), 0x80.toByte(), byteArrayOf(if (enabled) 0x01 else 0x00, startHour.toByte(), 0x00, endHour.toByte(), 0x00, intervalMin.toByte()))
    fun buildDndPacket(enabled: Boolean, startHour: Int = 23, endHour: Int = 7): ByteArray =
        buildFrame(0x76.toByte(), 0x80.toByte(), byteArrayOf(if (enabled) 0x01 else 0x00, startHour.toByte(), 0x00, endHour.toByte(), 0x00))
    fun buildDrinkWaterPacket(enabled: Boolean): ByteArray = buildFrame(0x78.toByte(), 0x80.toByte(), byteArrayOf(if (enabled) 0x01 else 0x00))
    fun buildCameraModePacket(enter: Boolean): ByteArray = buildFrame(0x79.toByte(), 0x80.toByte(), byteArrayOf(if (enter) 0x01 else 0x00))
    fun buildAlarmPacket(alarmId: Int, enabled: Boolean, hour: Int, minute: Int, repeatMask: Int = 0x7F): ByteArray =
        buildFrame(0x73.toByte(), 0x80.toByte(), byteArrayOf(alarmId.toByte(), if (enabled) 0x01 else 0x00, hour.toByte(), minute.toByte(), repeatMask.toByte()))

    fun buildWeatherPacket(tempCelsius: Int, conditionCode: Int): ByteArray {
        val isNegative = tempCelsius < 0
        val absTemp = kotlin.math.abs(tempCelsius).coerceAtMost(60)
        val encodedTemp = if (isNegative) (absTemp or 0x80) else absTemp
        val mappedIcon = when (conditionCode) {
            0 -> 0x00
            1, 2, 3 -> 0x01
            in 51..82 -> 0x03
            in 95..99 -> 0x04
            else -> 0x01
        }
        return buildFrame(0x7E.toByte(), 0x80.toByte(), byteArrayOf(mappedIcon.toByte(), (encodedTemp and 0xFF).toByte()))
    }

    fun buildContactPushPackets(name: String, phone: String, mtuPayloadLimit: Int = 200): List<ByteArray> {
        val nameBytes = name.take(24).toByteArray(Charsets.UTF_8)
        val phoneBytes = phone.take(20).toByteArray(Charsets.UTF_8)
        val payload = ByteArray(2 + nameBytes.size + phoneBytes.size)
        payload[0] = nameBytes.size.toByte()
        payload[1] = phoneBytes.size.toByte()
        nameBytes.copyInto(payload, 2)
        phoneBytes.copyInto(payload, 2 + nameBytes.size)
        return chunkForMtu(buildFrame(0xA2.toByte(), 0x80.toByte(), payload), mtuPayloadLimit)
    }

    fun buildNotificationPackets(appId: Byte, title: String, body: String, mtuPayloadLimit: Int = 200): List<ByteArray> {
        val combined = if (title.isNotBlank() && body.isNotBlank()) "$title: $body" else title.ifBlank { body }
        val utf8 = combined.toByteArray(Charsets.UTF_8)
        val trimmed = if (utf8.size > 160) utf8.copyOf(160) else utf8
        val payload = ByteArray(2 + trimmed.size)
        payload[0] = appId
        payload[1] = 0x02
        trimmed.copyInto(payload, destinationOffset = 2)
        return chunkForMtu(buildFrame(0x72.toByte(), 0x80.toByte(), payload), mtuPayloadLimit)
    }

    fun convertBitmapToRgb565(bitmap: Bitmap, targetW: Int = 240, targetH: Int = 284): ByteArray {
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val out = ByteArrayOutputStream(targetW * targetH * 2)
        val pixels = IntArray(targetW * targetH)
        scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        for (px in pixels) {
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val rgb565 = ((r and 0xF8) shl 8) or ((g and 0xFC) shl 3) or (b shr 3)
            out.write((rgb565 shr 8) and 0xFF)
            out.write(rgb565 and 0xFF)
        }
        return out.toByteArray()
    }

    fun buildWatchfaceHeaderPacket(totalBytes: Int, width: Int, height: Int): ByteArray {
        val payload = byteArrayOf(
            ((totalBytes shr 24) and 0xFF).toByte(),
            ((totalBytes shr 16) and 0xFF).toByte(),
            ((totalBytes shr 8) and 0xFF).toByte(),
            (totalBytes and 0xFF).toByte(),
            ((width shr 8) and 0xFF).toByte(),
            (width and 0xFF).toByte(),
            ((height shr 8) and 0xFF).toByte(),
            (height and 0xFF).toByte()
        )
        return buildFrame(0x95.toByte(), 0x80.toByte(), payload)
    }

    fun chunkForMtu(data: ByteArray, mtuPayloadLimit: Int = 20): List<ByteArray> {
        val safeChunk = mtuPayloadLimit.coerceIn(20, 480)
        if (data.size <= safeChunk) return listOf(data)
        val chunks = mutableListOf<ByteArray>()
        var offset = 0
        var seq = 0
        while (offset < data.size) {
            if (seq == 0) {
                val end = (offset + safeChunk).coerceAtMost(data.size)
                chunks.add(data.copyOfRange(offset, end))
                offset = end
            } else {
                val sliceLen = (safeChunk - 1).coerceAtMost(data.size - offset)
                val packet = ByteArray(1 + sliceLen)
                packet[0] = (seq and 0xFF).toByte()
                data.copyInto(packet, destinationOffset = 1, startIndex = offset, endIndex = offset + sliceLen)
                chunks.add(packet)
                offset += sliceLen
            }
            seq++
        }
        return chunks
    }

    fun parseHexString(hex: String): ByteArray? {
        val clean = hex.replace("0x", "", ignoreCase = true).replace(Regex("[^0-9A-Fa-f]"), "")
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        return ByteArray(clean.length / 2) { i -> clean.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }

    fun toHexString(bytes: ByteArray): String = bytes.joinToString(" ") { "%02X".format(it) }

    data class ParsedTelemetry(
        val batteryPercent: Int? = null,
        val heartRateBpm: Int? = null,
        val spo2Percent: Int? = null,
        val bpSystolic: Int? = null,
        val bpDiastolic: Int? = null,
        val steps: Int? = null,
        val calories: Int? = null,
        val firmwareVersion: String? = null,
        val findPhoneTriggered: Boolean = false,
        val note: String? = null
    )

    private fun read24(data: ByteArray, idx: Int): Int {
        if (idx + 2 >= data.size) return -1
        return ((data[idx].toInt() and 0xFF) shl 16) or ((data[idx + 1].toInt() and 0xFF) shl 8) or (data[idx + 2].toInt() and 0xFF)
    }

    fun parseIncomingPacket(characteristicUuid: String, data: ByteArray): ParsedTelemetry {
        val lowerUuid = characteristicUuid.lowercase()
        if (lowerUuid.contains("2a19") && data.isNotEmpty()) {
            return ParsedTelemetry(batteryPercent = data[0].toInt() and 0xFF, note = "Standard BLE Battery")
        }
        if (lowerUuid.contains("2a37") && data.size >= 2) {
            val flags = data[0].toInt() and 0xFF
            val hr = if ((flags and 0x01) == 0) data[1].toInt() and 0xFF
            else if (data.size >= 3) (data[1].toInt() and 0xFF) or ((data[2].toInt() and 0xFF) shl 8) else 0
            return ParsedTelemetry(heartRateBpm = hr, note = "Standard BLE Heart Rate")
        }
        if (data.size >= 6 && data[0] == 0xAB.toByte()) {
            val cmd = data[4].toInt() and 0xFF
            val sub = data[5].toInt() and 0xFF
            return when (cmd) {
                0x20 -> {
                    val fw = if (data.size >= 9) "v${data[6].toInt() and 0xFF}.${data[7].toInt() and 0xFF}.${data[8].toInt() and 0xFF}" else "SiFli FW"
                    ParsedTelemetry(firmwareVersion = fw, note = "Watch Handshake / Firmware $fw (0x20)")
                }
                0x21 -> ParsedTelemetry(note = "Watch Capabilities ACK (0x21)")
                0x91 -> {
                    val bat = if (data.size >= 8) (data[7].toInt() and 0xFF).coerceIn(0, 100)
                    else if (data.size >= 7) (data[6].toInt() and 0xFF).coerceIn(0, 100) else null
                    ParsedTelemetry(batteryPercent = bat, note = "WearFit Battery ${bat ?: "?"}% (0x91)")
                }
                0x31 -> {
                    val v1 = if (data.size >= 7) data[6].toInt() and 0xFF else 0
                    val v2 = if (data.size >= 8) data[7].toInt() and 0xFF else 0
                    when (sub) {
                        0x0A -> ParsedTelemetry(heartRateBpm = if (v1 in 35..220) v1 else null, note = "Heart Rate $v1 bpm (0x31)")
                        0x12 -> ParsedTelemetry(spo2Percent = if (v1 in 70..100) v1 else null, note = "SpO2 $v1% (0x31)")
                        0x22 -> ParsedTelemetry(bpSystolic = if (v1 in 70..200) v1 else null, bpDiastolic = if (v2 in 40..130) v2 else null, note = "BP $v1/$v2 mmHg (0x31)")
                        else -> ParsedTelemetry(heartRateBpm = if (v1 in 35..220) v1 else null, note = "Sensor Frame 0x31/$sub")
                    }
                }
                0x51 -> {
                    // Guard against WearFit 0x51 date-prefixed frames (where bytes 6..8 are YY MM DD like 0x1B 01 01 = 1769729)
                    val s6 = read24(data, 6)
                    val s11 = read24(data, 11)
                    val s12 = read24(data, 12)
                    when {
                        sub == 0x08 && s6 in 0..150_000 -> {
                            val kcal = read24(data, 9).takeIf { it in 0..20_000 }
                            ParsedTelemetry(steps = s6, calories = kcal, note = "Steps=$s6 Kcal=${kcal ?: 0} (0x51/08)")
                        }
                        s6 in 0..150_000 && data.size >= 12 -> {
                            val kcal = read24(data, 9).takeIf { it in 0..20_000 }
                            ParsedTelemetry(steps = s6, calories = kcal, note = "Steps=$s6 Kcal=${kcal ?: 0} (0x51)")
                        }
                        s11 in 0..150_000 && data.size >= 14 -> {
                            val kcal = read24(data, 14).takeIf { it in 0..20_000 }
                            ParsedTelemetry(steps = s11, calories = kcal, note = "Steps=$s11 (0x51 date-prefixed)")
                        }
                        s12 in 0..150_000 && data.size >= 15 -> {
                            ParsedTelemetry(steps = s12, note = "Steps=$s12 (0x51 alt)")
                        }
                        else -> ParsedTelemetry(note = "Health History Frame 0x51/$sub (${data.size}B)")
                    }
                }
                0x7D -> ParsedTelemetry(findPhoneTriggered = true, note = "Watch triggered Find Phone! (0x7D)")
                0x81 -> ParsedTelemetry(note = "Watch pressed Call Reject (0x81)")
                0x82 -> ParsedTelemetry(note = "Watch pressed Call Mute (0x82)")
                else -> ParsedTelemetry(note = "WearFit RX CMD=0x%02X".format(cmd))
            }
        }
        return ParsedTelemetry(note = "Vendor RX (${data.size} B)")
    }
}
