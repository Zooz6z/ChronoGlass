package com.zeyad.chronoglass

import com.zeyad.chronoglass.ble.WearFitProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WearFitProtocolTest {
    @Test
    fun findWatchFrameMatchesWearFitFormat() {
        assertEquals("AB 00 03 FF 71 80", WearFitProtocol.toHexString(WearFitProtocol.buildFindWatchPacket()))
    }

    @Test
    fun parsesHk11FirmwareResponse() {
        val rx = WearFitProtocol.parseHexString("AB 00 06 FF 20 80 05 03 31")!!
        val parsed = WearFitProtocol.parseIncomingPacket("6e400003-b5a3-f393-e0a9-e50e24dcca9e", rx)
        assertEquals("v5.3.49", parsed.firmwareVersion)
    }

    @Test
    fun rejectsBogusDatePrefixAsSteps() {
        val rx = WearFitProtocol.parseHexString("AB 00 09 FF 51 11 1B 01 01 00 00 00")!!
        val parsed = WearFitProtocol.parseIncomingPacket("6e400003-b5a3-f393-e0a9-e50e24dcca9e", rx)
        assertNull(parsed.steps)
    }

    @Test
    fun arabicNotificationChunksCleanly() {
        val chunks = WearFitProtocol.buildNotificationPackets(WearFitProtocol.APP_WHATSAPP, "زياد", "تجربة إشعار عربي كامل", 20)
        assertTrue(chunks.isNotEmpty() && chunks.all { it.size <= 20 })
    }
}
