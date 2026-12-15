package com.rendyhd.vicu.data.remote

import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.auth.FakeNetworkMonitor
import com.rendyhd.vicu.auth.InMemoryTokenStorage
import com.rendyhd.vicu.auth.LoginHarness
import com.rendyhd.vicu.auth.LoginHarness.Companion.unauthorized
import com.rendyhd.vicu.auth.RecordingAuthHooks
import com.rendyhd.vicu.auth.authTestJson
import com.rendyhd.vicu.auth.authTestJsonHeaders
import com.rendyhd.vicu.data.remote.api.CreateProjectDto
import com.rendyhd.vicu.data.remote.api.LoginRequestDto
import com.rendyhd.vicu.data.remote.api.VikunjaApiException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.charset
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.utils.io.charsets.Charsets
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Vikunja API requests omit the deprecated `Accept-Charset` header (RFC 9110 §12.5.2; OWASP CRS
 * 920450) while keeping UTF-8 text encoding, response decoding, and `Content-Type` charsets intact.
 */
class KtorClientFactoryAcceptCharsetTest {

    private fun HttpRequestData.hasAcceptCharset(): Boolean =
        headers.names().any { it.equals(HttpHeaders.AcceptCharset, ignoreCase = true) } ||
            body.headers.names().any { it.equals(HttpHeaders.AcceptCharset, ignoreCase = true) }

    @Test
    fun `project list request omits Accept-Charset and round-trips UTF-8 project names`() = runTest {
        val seen = Mutex()
        val requests = mutableListOf<HttpRequestData>()
        val titles = listOf("Café ☕", "日本語プロジェクト", "Überblick — Grüße")
        val h = LoginHarness { request ->
            seen.withLock { requests += request }
            respond(
                content = """{"items":[{"id":1,"title":"${titles[0]}"},{"id":2,"title":"${titles[1]}"},{"id":3,"title":"${titles[2]}"}],"total":3,"page":1,"per_page":100,"total_pages":1}""",
                status = HttpStatusCode.OK,
                headers = authTestJsonHeaders,
            )
        }
        h.signIn()

        val projects = h.api.getAllProjects()

        val captured = seen.withLock { requests.toList() }
        assertEquals(1, captured.size)
        assertEquals("/api/v2/projects", captured.single().url.encodedPath)
        assertTrue(!captured.single().hasAcceptCharset(), "Accept-Charset must be omitted: ${captured.single().headers}")
        assertEquals(titles, projects.map { it.title })
        h.close()
    }

    @Test
    fun `creating and updating a project omits Accept-Charset and round-trips UTF-8 titles`() = runTest {
        val createdTitle = "Café — 日本語 📋"
        val updatedTitle = "Überblick 🚀"
        val seen = Mutex()
        val requests = mutableListOf<Pair<HttpRequestData, String>>()

        val h = LoginHarness { request ->
            val rawBody = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()
            seen.withLock { requests += request to rawBody }
            when {
                request.method == HttpMethod.Post && request.url.encodedPath == "/api/v2/projects" -> respond(
                    content = """{"id":10,"title":"$createdTitle"}""",
                    status = HttpStatusCode.Created,
                    headers = authTestJsonHeaders,
                )
                request.method == HttpMethod.Patch && request.url.encodedPath == "/api/v2/projects/10" -> respond(
                    content = """{"id":10,"title":"$updatedTitle"}""",
                    status = HttpStatusCode.OK,
                    headers = authTestJsonHeaders,
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
        h.signIn()

        val created = h.api.createProject(CreateProjectDto(title = createdTitle))
        val updated = h.api.updateProject(10, buildJsonObject { put("title", updatedTitle) })

        val captured = seen.withLock { requests.toList() }
        assertEquals(2, captured.size)

        val (postReq, postBody) = captured[0]
        assertTrue(!postReq.hasAcceptCharset(), "POST must omit Accept-Charset: ${postReq.headers}")
        assertEquals(ContentType.Application.Json, postReq.body.contentType?.withoutParameters())
        assertTrue(postBody.contains(createdTitle), "UTF-8 title sent verbatim: $postBody")
        assertEquals(createdTitle, created.title)

        val (patchReq, patchBody) = captured[1]
        assertTrue(!patchReq.hasAcceptCharset(), "PATCH must omit Accept-Charset: ${patchReq.headers}")
        assertEquals("application/merge-patch+json", patchReq.body.contentType?.withoutParameters()?.toString())
        assertTrue(patchBody.contains(updatedTitle), "UTF-8 title sent verbatim: $patchBody")
        assertEquals(updatedTitle, updated.title)
        h.close()
    }

    @Test
    fun `tasks and login and 401 token check requests all omit Accept-Charset`() = runTest {
        val seen = Mutex()
        val requests = mutableListOf<HttpRequestData>()
        val h = LoginHarness { request ->
            seen.withLock { requests += request }
            when {
                request.method == HttpMethod.Post && request.url.encodedPath == "/api/v2/login" -> respond(
                    content = """{"token":"jwt"}""",
                    status = HttpStatusCode.OK,
                    headers = authTestJsonHeaders,
                )
                request.method == HttpMethod.Get && request.url.encodedPath == "/api/v2/tasks" -> respond(
                    content = """{"items":[],"total":0,"page":1,"per_page":100,"total_pages":1}""",
                    status = HttpStatusCode.OK,
                    headers = authTestJsonHeaders,
                )
                request.method == HttpMethod.Post && request.url.encodedPath == "/api/v2/tasks/12/comments" -> unauthorized()
                request.method == HttpMethod.Get && request.url.encodedPath == "/api/v2/projects" -> respond(
                    content = """{"items":[],"total":0,"page":1,"per_page":1,"total_pages":1}""",
                    status = HttpStatusCode.OK,
                    headers = authTestJsonHeaders,
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
        h.signIn()

        h.api.login(LoginRequestDto(username = "maya", password = "secret"))
        h.api.getTasksPage()
        assertFailsWith<VikunjaApiException> { h.api.createComment(12, "<p>hi</p>") }

        val captured = seen.withLock { requests.toList() }
        assertEquals(4, captured.size)
        for (req in captured) {
            assertTrue(
                !req.hasAcceptCharset(),
                "${req.method.value} ${req.url.encodedPath} must omit Accept-Charset: ${req.headers}",
            )
        }
        h.close()
    }

    @Test
    fun `plain text bodies keep charset on Content-Type while omitting Accept-Charset`() = runTest {
        val payload = "Café — 日本語"
        val seen = Mutex()
        var captured: HttpRequestData? = null

        val storage = InMemoryTokenStorage().apply {
            storeVikunjaUrl(LoginHarness.ORIGINAL_SERVER)
        }
        val baseUrlHolder = BaseUrlHolder(storage).apply { baseUrl = LoginHarness.ORIGINAL_SERVER }
        val authManager = AuthManager(
            platformAuthHooks = RecordingAuthHooks(),
            tokenStorage = storage,
            apiServiceProvider = { error("not used") },
            appScope = backgroundScope,
            networkMonitor = FakeNetworkMonitor(),
            deviceTokenTitle = { "Vicu — Test" },
        )
        val client = KtorClientFactory.create(
            engine = MockEngine { request ->
                seen.withLock { captured = request }
                respond(content = payload, status = HttpStatusCode.OK)
            },
            json = authTestJson,
            baseUrlHolder = baseUrlHolder,
            authManager = authManager,
        )

        val responseText = client.post("echo") { setBody(payload) }.bodyAsText()

        val req = assertNotNull(seen.withLock { captured })
        assertTrue(!req.hasAcceptCharset(), "Accept-Charset must be omitted: ${req.headers}")
        val body = req.body as TextContent
        assertEquals(Charsets.UTF_8, body.contentType.charset())
        assertEquals(payload, body.bytes().decodeToString())
        assertEquals(payload, responseText)
        client.close()
    }

    @Test
    fun `omitAcceptCharset strips Ktor's default Accept-Charset on a plain HttpClient`() = runTest {
        val seen = Mutex()
        val requests = mutableListOf<HttpRequestData>()
        val client = HttpClient(
            MockEngine { request ->
                seen.withLock { requests += request }
                respond(content = "ok", status = HttpStatusCode.OK)
            },
        ).omitAcceptCharset()

        assertEquals("ok", client.get("https://tasks.example.com/api/v2/avatar/maya").bodyAsText())

        val req = seen.withLock { requests.single() }
        assertTrue(!req.hasAcceptCharset(), "Accept-Charset must be omitted: ${req.headers}")
        client.close()
    }
}
