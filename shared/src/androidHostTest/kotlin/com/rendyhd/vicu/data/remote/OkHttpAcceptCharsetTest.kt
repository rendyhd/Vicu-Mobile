package com.rendyhd.vicu.data.remote

import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.auth.FakeNetworkMonitor
import com.rendyhd.vicu.auth.InMemoryTokenStorage
import com.rendyhd.vicu.auth.RecordingAuthHooks
import com.rendyhd.vicu.auth.authTestJson
import com.rendyhd.vicu.data.remote.api.CreateProjectDto
import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.sun.net.httpserver.HttpServer
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/**
 * End-to-end wire check over Android's OkHttp engine: outgoing Vikunja API requests carry no
 * `Accept-Charset` header (OWASP CRS 920450), while `Content-Type` and UTF-8 payloads round-trip.
 */
class OkHttpAcceptCharsetTest {

    private data class CapturedHttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, List<String>>,
        val body: String,
    )

    @Test
    fun `OkHttp - project list and create omit Accept-Charset on the wire and round-trip UTF-8`() = runBlocking {
        val utf8Title = "Café — 日本語 📋"
        val captured = CopyOnWriteArrayList<CapturedHttpRequest>()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/api/v2/projects") { exchange ->
            val body = exchange.requestBody.readBytes().decodeToString()
            captured += CapturedHttpRequest(
                method = exchange.requestMethod,
                path = exchange.requestURI.rawPath,
                headers = exchange.requestHeaders.entries.associate { it.key to it.value.toList() },
                body = body,
            )
            val (status, responseBody) = when (exchange.requestMethod) {
                "GET" -> 200 to
                    """{"items":[{"id":1,"title":"$utf8Title"}],"total":1,"page":1,"per_page":100,"total_pages":1}"""
                "POST" -> 201 to """{"id":2,"title":"$utf8Title"}"""
                else -> 404 to "{}"
            }
            val bytes = responseBody.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()

        val serverUrl = "http://127.0.0.1:${server.address.port}"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val storage = InMemoryTokenStorage().apply {
            storeApiToken("test-token", Long.MAX_VALUE)
            storeAuthMethod("api_token")
            storeVikunjaUrl(serverUrl)
        }
        val baseUrlHolder = BaseUrlHolder(storage).apply {
            baseUrl = serverUrl
        }
        lateinit var api: VikunjaApiService
        val authManager = AuthManager(
            platformAuthHooks = RecordingAuthHooks(),
            tokenStorage = storage,
            apiServiceProvider = { api },
            appScope = scope,
            networkMonitor = FakeNetworkMonitor(),
            deviceTokenTitle = { "Vicu — Test" },
        )
        val client = KtorClientFactory.create(
            engine = OkHttp.create(),
            json = authTestJson,
            baseUrlHolder = baseUrlHolder,
            authManager = authManager,
        )
        api = VikunjaApiService(client, authTestJson)

        try {
            val projects = api.getAllProjects()
            val created = api.createProject(CreateProjectDto(title = utf8Title))

            assertEquals(listOf(utf8Title), projects.map { it.title })
            assertEquals(utf8Title, created.title)
        } finally {
            client.close()
            scope.cancel()
            server.stop(0)
        }

        assertEquals(2, captured.size)
        for (req in captured) {
            assertFalse(
                "Wire request must omit Accept-Charset (${req.method} ${req.path}): ${req.headers}",
                req.headers.keys.any { it.equals("Accept-Charset", ignoreCase = true) },
            )
        }
        val postReq = captured[1]
        assertTrue(
            "POST keeps Content-Type header: ${postReq.headers}",
            postReq.headers.entries.any { (k, v) ->
                k.equals("Content-Type", ignoreCase = true) &&
                    v.any { it.contains("application/json", ignoreCase = true) }
            },
        )
        assertTrue("POST body carries UTF-8 title verbatim: ${postReq.body}", postReq.body.contains(utf8Title))
    }
}
