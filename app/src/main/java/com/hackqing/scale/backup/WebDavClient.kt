package com.hackqing.scale.backup

import java.io.IOException
import java.io.OutputStream
import java.net.URI
import java.net.URL
import java.util.Base64
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

internal const val NAS_WEBDAV_URL = "https://192.168.50.29:8443/hackqing/"

internal class WebDavDestination(address: String, username: String, password: String) {
    private val directory = try {
        URI(address.trim())
    } catch (e: java.net.URISyntaxException) {
        throw IllegalArgumentException("Invalid WebDAV URL", e)
    }

    val directoryUrl = directory.let {
        require(it.scheme.equals("https", true) && it.host != null)
        require(it.rawUserInfo == null && it.rawQuery == null && it.rawFragment == null)
        require(it.port == -1 || it.port in 1..65535)
        require(':' !in username && (username.isNotEmpty() || password.isEmpty()))
        URI(it.normalize().toASCIIString().trimEnd('/') + "/").toURL()
    }

    val authorization: String? = username.takeIf(String::isNotEmpty)?.let {
        val encoded = Base64.getEncoder().encodeToString("$it:$password".toByteArray(Charsets.UTF_8))
        "Basic $encoded"
    }

    fun fileUrl(name: String): URL {
        require(name.matches(Regex("[a-zA-Z0-9_-][a-zA-Z0-9_.-]*")))
        return directoryUrl.toURI().resolve(name).toURL()
    }
}

internal class WebDavHttpException(val status: Int) : IOException("WebDAV HTTP $status")

internal class WebDavClient(private val destination: WebDavDestination) {
    fun verify() = connect("GET", destination.directoryUrl) {
        requireSuccess()
    }

    fun upload(name: String, contentType: String, size: Long? = null, write: (OutputStream) -> Unit) {
        connect("PUT", destination.fileUrl(name)) {
            doOutput = true
            setRequestProperty("Content-Type", contentType)
            setRequestProperty("If-None-Match", "*")
            if (size == null) setChunkedStreamingMode(64 * 1024)
            else setFixedLengthStreamingMode(size)
            outputStream.use(write)
            requireSuccess()
        }
    }

    private inline fun connect(method: String, url: URL, request: HttpsURLConnection.() -> Unit) {
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10_000
            connection.readTimeout = 30_000
            connection.useCaches = false
            destination.authorization?.let { connection.setRequestProperty("Authorization", it) }
            connection.request()
        } finally {
            connection.disconnect()
        }
    }

    private fun HttpsURLConnection.requireSuccess() {
        val status = responseCode
        if (status !in 200..299) throw WebDavHttpException(status)
    }
}

internal fun backupName(prefix: String, extension: String): String =
    "$prefix-${java.time.Instant.now().toString().replace(':', '-')}-${UUID.randomUUID()}.$extension"
