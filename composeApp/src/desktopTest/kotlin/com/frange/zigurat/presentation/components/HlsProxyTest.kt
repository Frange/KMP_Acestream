package com.frange.zigurat.presentation.components

import kotlin.test.Test
import kotlin.test.assertEquals

class HlsProxyTest {
    @Test
    fun playlistEntriesBecomeAbsoluteAndProxied() {
        val src = "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"\n#EXTINF:6.0,\nseg1.ts\nhttps://other.example/x/seg2.ts\n"
        val out = HlsProxy.rewrite(src, "https://example.com/live/list.m3u8?a=1") { "P(" + it + ")" }
        assertEquals(
            "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"P(https://example.com/live/key.bin)\"\n#EXTINF:6.0,\n" +
                "P(https://example.com/live/seg1.ts)\nP(https://other.example/x/seg2.ts)\n",
            out
        )
    }

    @Test
    fun localAddressesAreNotProxied() {
        assertEquals("http://127.0.0.1:6878/ace/x.m3u8", HlsProxy.wrap("http://127.0.0.1:6878/ace/x.m3u8"))
    }

    /** Manual check against a real stream: HLS_PROXY_URL=<address> keeps the proxy up for a while and prints where. */
    @Test
    fun manualServe() {
        val url = System.getenv("HLS_PROXY_URL") ?: return
        java.io.File(System.getenv("HLS_PROXY_OUT")).writeText(HlsProxy.wrap(url))
        Thread.sleep(60_000)
    }
}
