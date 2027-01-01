package com.zeyad.chronoglass.ble

import java.util.Calendar

/**
 * Clean-room WearFit / SiFli SF32LB525 BLE Packet Codec.
 * Implements standard 0xAB 0x00 framing used across WearFit-compatible watches
 * plus MTU-aware chunking and raw hex parsing for live GATT Lab discovery.
 */
object WearFitProtocol {

    // App Notification Type IDs (WearFit / Chronos compatible mapping)
    const val APP_CALL: Byte = 0x01
    const val APP_SMS: Byte = 0x03
    const val APP_WHATSAPP: Byte = 0x0A
    const val APP_FACEBOOK: Byte = 0x08
    const val APP_INSTAGRAM: Byte = 0x0C
    const val APP_TWITTER: Byte = 0x09
    const val APP_TELEGRAM: Byte = 0x16
    const val APP_GMAIL: Byte = 0x07
    const val APP_GENERIC: Byte = 0x0E

    fun mapPackageToAppId(packageName: String): Byte = when {
        packageName.contains("whatsapp", ignoreCase = true) -> APP_WHATSAPP
        packageName.contains("telegram", ignoreCase = true) -> APP_TELEGRAM
        packageName.contains("instagram", ignoreCase = true) -> APP_INSTAGRAM
        packageName.contains("facebook", ignoreCase = true) || packageName.contains("orca", ignoreCase = true) -> APP_FACEBOOK
        packageName.contains("gm", ignoreCase = true) || packageName.contains("mail", ignoreCase = true) -> APP_GMAIL
        packageName.contains("messaging", ignoreCase = true) || packageName.contains("mms", ignoreCase = true) -> APP_SMS
        packageName.contains("dialer", ignoreCase = true) || packageName.contains("telecom", ignoreCase = true) -> APP_CALL
        else -> APP_GENERIC
    }

    /**
     * Build standard WearFit 0xAB frame:
     * [0xAB, 0x00, lenLo, 0xFF, cmd, subCmd, ...payload]
     */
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

    /** Sync current phone date & time to the watch (CMD 0x93). */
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
        return buildFrame(cmd = 0x93.toByte(), subCmd = 0x80.toByte(), payload = payload)
    }

    /** Find Watch vibration/ring trigger (CMD 0x71). */
    fun buildFindWatchPacket(): ByteArray =
        buildFrame(cmd = 0x71.toByte(), subCmd = 0x80.toByte())

    /** Trigger Heart Rate / SpO2 single measurement (CMD 0x31). */
    fun buildMeasureHeartRatePacket(start: Boolean = true): ByteArray =
        buildFrame(
            cmd = 0x31.toByte(),
            subCmd = 0x0A.toByte(),
            payload = byteArrayOf(if (start) 0x01 else 0x00)
        )

    /** Request current steps / sleep / battery summary (CMD 0x51). */
    fun buildSyncHealthPacket(): ByteArray =
        buildFrame(cmd = 0x51.toByte(), subCmd = 0x80.toByte())

    /** Push Weather temperature & condition code (CMD 0x7E). */
    fun buildWeatherPacket(tempCelsius: Int, conditionCode: Int): ByteArray {
        val isNegative = tempCelsius < 0
        val absTemp = kotlin.math.abs(tempCelsius).coerceAtMost(60)
        val encodedTemp = if (isNegative) (absTemp or 0x80) else absTemp
        val payload = byteArrayOf(
            (conditionCode and 0xFF).toByte(),
            (encodedTemp and 0xFF).toByte()
        )
        return buildFrame(cmd = 0x7E.toByte(), subCmd = 0x80.toByte(), payload = payload)
    }

    /**
     * Push Notification (CMD 0x72) with UTF-8 Arabic & English support,
     * truncated safely to 120 UTF-8 bytes and split across BLE MTU chunks.
     */
    fun buildNotificationPackets(
        appId: Byte,
        title: String,
        body: String,
        mtuPayloadLimit: Int = 20
    ): List<ByteArray> {
        val combined = if (title.isNotBlank()) "$title: $body" else body
        val utf8 = combined.toByteArray(Charsets.UTF_8)
        val trimmed = if (utf8.size > 120) utf8.copyOf(120) else utf8
        val payload = ByteArray(2 + trimmed.size)
        payload[0] = appId
        payload[1] = 0x02 // Push message flag
        trimmed.copyInto(payload, destinationOffset = 2)
        val fullFrame = buildFrame(cmd = 0x72.toByte(), subCmd = 0x80.toByte(), payload = payload)
        return chunkForMtu(fullFrame, mtuPayloadLimit)
    }

    fun chunkForMtu(data: ByteArray, mtuPayloadLimit: Int = 20): List<ByteArray> {
        val safeChunk = mtuPayloadLimit.coerceIn(20, 244)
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
        val clean = hex.replace("0x", "", ignoreCase = true)
            .replace(Regex("[^0-9A-Fa-f]"), "")
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun toHexString(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it) }

    /** Best-effort parser for incoming WearFit / Standard BLE telemetry packets. */
    data class ParsedTelemetry(
        val batteryPercent: Int? = null,
        val heartRateBpm: Int? = null,
        val spo2Percent: Int? = null,
        val steps: Int? = null,
        val note: String? = null
    )

    fun parseIncomingPacket(characteristicUuid: String, data: ByteArray): ParsedTelemetry {
        val lowerUuid = characteristicUuid.lowercase()
        if (lowerUuid.contains("2a19") && data.isNotEmpty()) {
            return ParsedTelemetry(batteryPercent = data[0].toInt() and 0xFF, note = "Standard BLE Battery")
        }
        if (lowerUuid.contains("2a37") && data.size >= 2) {
            val flags = data[0].toInt() and 0xFF
            val hr = if ((flags and 0x01) == 0) {
                data[1].toInt() and 0xFF
            } else if (data.size >= 3) {
                (data[1].toInt() and 0xFF) or ((data[2].toInt() and 0xFF) shl 8)
            } else 0
            return ParsedTelemetry(heartRateBpm = hr, note = "Standard BLE Heart Rate")
        }
        // WearFit 0xAB frame parsing
        if (data.size >= 7 && data[0] == 0xAB.toByte()) {
            val cmd = data[4].toInt() and 0xFF
            return when (cmd) {
                0x91 -> ParsedTelemetry(
                    batteryPercent = (data[7.coerceAtMost(data.lastIndex)].toInt() and 0xFF).coerceIn(0, 100),
                    note = "WearFit Battery Frame (0x91)"
                )
                0x31 -> {
                    val hr = data[6].toInt() and 0xFF
                    ParsedTelemetry(
                        heartRateBpm = if (hr in 35..220) hr else null,
                        note = "WearFit HR Frame (0x31)"
                    )
                }
                0x51 -> {
                    if (data.size >= 10) {
                        val steps = ((data[6].toInt() and 0xFF) shl 16) or
                            ((data[7].toInt() and 0xFF) shl 8) or
                            (data[8].toInt() and 0xFF)
                        ParsedTelemetry(steps = steps, note = "WearFit Steps Frame (0x51)")
                    } else ParsedTelemetry(note = "WearFit Health Frame (0x51)")
                }
                0x7D -> ParsedTelemetry(note = "Watch triggered Find Phone (0x7D)")
                else -> ParsedTelemetry(note = "WearFit Frame CMD=0x%02X".format(cmd))
            }
        }
        return ParsedTelemetry(note = "Vendor RX (${data.size} bytes)")
    }
}
