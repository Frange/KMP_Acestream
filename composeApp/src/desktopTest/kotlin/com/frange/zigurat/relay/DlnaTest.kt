package com.frange.zigurat.relay

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DlnaTest {
    @Test fun playSendsStopSetUriAndPlay() {
        val calls = mutableListOf<Pair<String, String>>()
        val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        s.createContext("/ctl") { ex ->
            calls += (ex.requestHeaders.getFirst("SOAPACTION") ?: "") to ex.requestBody.readBytes().decodeToString()
            ex.sendResponseHeaders(200, -1); ex.close()
        }
        s.start()
        try {
            val r = Dlna.Renderer("uuid:x", "TV", "http://127.0.0.1:${s.address.port}/ctl", "127.0.0.1")
            Dlna.play(r, "http://192.168.1.5:8080/stream.ts", "DAZN & M+ <1>")
            assertEquals(3, calls.size)
            assertTrue(calls[0].first.endsWith("#Stop\""))
            assertTrue(calls[1].first.endsWith("#SetAVTransportURI\""))
            assertTrue(calls[1].second.contains("<CurrentURI>http://192.168.1.5:8080/stream.ts</CurrentURI>"))
            assertTrue(calls[1].second.contains("DAZN &amp;amp; M+ &amp;lt;1&amp;gt;"), calls[1].second)
            assertTrue(calls[2].first.endsWith("#Play\""))
        } finally { s.stop(0) }
    }
}
