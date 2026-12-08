package com.frange.zigurat.relay

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URL

/** Minimal UPnP/DLNA control point: finds TVs (MediaRenderer) and tells them to play a URL. */
object Dlna {
    data class Renderer(val id: String, val name: String, val controlUrl: String, val host: String)

    private const val AVT = "urn:schemas-upnp-org:service:AVTransport:1"

    fun discover(timeoutMs: Int = 3500): List<Renderer> {
        val locations = linkedSetOf<String>()
        val group = InetAddress.getByName("239.255.255.250")
        // One search per network interface, so a PC with several adapters still finds the TV
        val addrs = NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && it.supportsMulticast() }
            .flatMap { it.inetAddresses.toList() }.filterIsInstance<java.net.Inet4Address>()
        for (local in addrs.ifEmpty { listOf(null) }) {
            try {
                DatagramSocket(0, local).use { s ->
                    s.soTimeout = 400
                    val msg = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\n" +
                        "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n").toByteArray()
                    repeat(2) { s.send(DatagramPacket(msg, msg.size, group, 1900)) }
                    val end = System.currentTimeMillis() + timeoutMs / maxOf(1, addrs.size).coerceAtMost(3)
                    val buf = ByteArray(2048)
                    while (System.currentTimeMillis() < end) {
                        try {
                            val p = DatagramPacket(buf, buf.size); s.receive(p)
                            val text = String(p.data, 0, p.length)
                            Regex("(?im)^location:\\s*(\\S+)").find(text)?.groupValues?.get(1)?.let { locations += it }
                        } catch (_: java.net.SocketTimeoutException) {}
                    }
                }
            } catch (_: Exception) {}
        }
        return locations.mapNotNull { describe(it) }.distinctBy { it.id }
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 2500; c.readTimeout = 4000
        return try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
    }

    private fun describe(location: String): Renderer? = try {
        val xml = get(location)
        val name = Regex("<friendlyName>(.*?)</friendlyName>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.trim().orEmpty()
        val udn = Regex("<UDN>(.*?)</UDN>").find(xml)?.groupValues?.get(1)?.trim() ?: location
        // the AVTransport service block holds the control URL
        val svc = Regex("<service>.*?</service>", RegexOption.DOT_MATCHES_ALL).findAll(xml)
            .map { it.value }.firstOrNull { it.contains("AVTransport") }
        val ctl = svc?.let { Regex("<controlURL>(.*?)</controlURL>").find(it)?.groupValues?.get(1)?.trim() }
        if (ctl == null) null else {
            val base = URL(location)
            val abs = URL(base, ctl).toString()
            Renderer(udn, name.ifBlank { base.host }, abs, base.host)
        }
    } catch (_: Exception) { null }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun soap(controlUrl: String, action: String, args: String) {
        val body = """<?xml version="1.0" encoding="utf-8"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:$action xmlns:u="$AVT">$args</u:$action></s:Body></s:Envelope>"""
        val c = URL(controlUrl).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.connectTimeout = 3000; c.readTimeout = 10000
        c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
        c.setRequestProperty("SOAPACTION", "\"$AVT#$action\"")
        try {
            c.outputStream.use { it.write(body.toByteArray()) }
            if (c.responseCode !in 200..299) {
                val err = c.errorStream?.bufferedReader()?.readText().orEmpty()
                val desc = Regex("<errorDescription>(.*?)</errorDescription>").find(err)?.groupValues?.get(1)
                error(desc ?: "TV answered ${c.responseCode}")
            }
        } finally { c.disconnect() }
    }

    fun play(r: Renderer, url: String, title: String) {
        val didl = """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"><item id="0" parentID="-1" restricted="1"><dc:title>${esc(title)}</dc:title><upnp:class>object.item.videoItem</upnp:class><res protocolInfo="http-get:*:video/mpeg:*">${esc(url)}</res></item></DIDL-Lite>"""
        runCatching { soap(r.controlUrl, "Stop", "<InstanceID>0</InstanceID>") }
        soap(r.controlUrl, "SetAVTransportURI",
            "<InstanceID>0</InstanceID><CurrentURI>${esc(url)}</CurrentURI><CurrentURIMetaData>${esc(didl)}</CurrentURIMetaData>")
        soap(r.controlUrl, "Play", "<InstanceID>0</InstanceID><Speed>1</Speed>")
    }

    fun stop(r: Renderer) = soap(r.controlUrl, "Stop", "<InstanceID>0</InstanceID>")

    /** The address of this computer that the TV can reach. */
    fun localAddressToward(host: String): String = DatagramSocket().use {
        it.connect(InetAddress.getByName(host), 9)
        it.localAddress.hostAddress
    }
}
