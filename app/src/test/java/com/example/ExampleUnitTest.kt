package com.example

import com.example.data.ai.ChatingTypingAiService
import com.example.data.model.AiChatMessage
import com.example.webrtc.WebRtcCallEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class ExampleUnitTest {

    @Test
    fun aiChatMessage_mapsSourceLinksCleanly() {
        val msg = AiChatMessage(
            id = "m1",
            role = "MODEL",
            text = "Darbhanga is a major city in Mithilanchal, Bihar.",
            sourceUrls = listOf("https://darbhanga.nic.in", "https://bihar.gov.in"),
            sourceTitles = listOf("Darbhanga District Portal", "")
        )
        assertFalse(msg.isUser)
        assertEquals(2, msg.sources.size)
        assertEquals("Darbhanga District Portal", msg.sources[0].title)
        assertEquals("https://darbhanga.nic.in", msg.sources[0].url)
        assertEquals("https://bihar.gov.in", msg.sources[1].title)
    }

    @Test
    fun aiService_mapsNetworkAndQuotaErrorsToFriendlyMessages() {
        val service = ChatingTypingAiService()
        val offlineMsg = service.mapFriendlyError(UnknownHostException("Unable to resolve host"))
        assertTrue(offlineMsg.contains("internet", ignoreCase = true))

        val quotaMsg = service.mapFriendlyError(RuntimeException("HTTP 429 RESOURCE_EXHAUSTED"))
        assertTrue(quotaMsg.contains("busy", ignoreCase = true))

        val appCheckMsg = service.mapFriendlyError(RuntimeException("HTTP 403 App Check token invalid"))
        assertTrue(appCheckMsg.contains("verification", ignoreCase = true))
        assertFalse(appCheckMsg.contains("403"))
    }

    @Test
    fun webRtc_buildIceServers_skipsPlaceholderAndIncludesValidTurnServer() {
        val defaultOnly = WebRtcCallEngine.buildIceServers(
            turnUrlsRaw = "MY_TURN_SERVER_URL",
            turnUsername = "MY_TURN_USERNAME",
            turnCredential = "MY_TURN_CREDENTIAL"
        )
        assertEquals(2, defaultOnly.size)

        val withTurn = WebRtcCallEngine.buildIceServers(
            turnUrlsRaw = "turn:turn.example.com:19403, turns:turn.example.com:5349?transport=tcp",
            turnUsername = "demo-user",
            turnCredential = "demo-token"
        )
        assertEquals(3, withTurn.size)
        val turnServer = withTurn.last()
        assertEquals(2, turnServer.urls.size)
        assertEquals("turn:turn.example.com:19403", turnServer.urls[0])
        assertEquals("demo-user", turnServer.username)
        assertEquals("demo-token", turnServer.password)

        val withJsStyleUrls = WebRtcCallEngine.buildIceServers(
            turnUrlsRaw = """urls: "stun:stun.relay.metered.ca:80", "turn:global.relay.metered.ca:80"""",
            turnUsername = "u1",
            turnCredential = "p1"
        )
        assertEquals(4, withJsStyleUrls.size)
        assertEquals("stun:stun.relay.metered.ca:80", withJsStyleUrls[2].urls[0])
        assertEquals("turn:global.relay.metered.ca:80", withJsStyleUrls[3].urls[0])
    }
}
