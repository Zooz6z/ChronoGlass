package com.zeyad.chronoglass

import com.zeyad.chronoglass.ble.WearFitProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WearFitProtocolTest {
    @Test
    fun findWatchFrameMatchesWearFitFormat() {
        val frame = WearFitProtocol.buildFindWatchPacket()
        assertEquals("AB 00 03 FF 71 80", WearFitProtocol.toHexString(frame))
    }

    @Test
    fun arabicNotificationChunksCleanly() {
        val chunks = WearFitProtocol.buildNotificationPackets(
            appId = WearFitProtocol.APP_WHATSAPP,
            title = "زياد",
            body = "تجربة إشعار عربي طويل للتأكد من تقسيم حزم البلوتوث بشكل سليم",
            mtuPayloadLimit = 20
        )
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.size <= 20 })
    }
}
