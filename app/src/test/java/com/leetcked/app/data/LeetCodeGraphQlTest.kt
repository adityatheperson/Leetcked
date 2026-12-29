package com.leetcked.app.data

import com.leetcked.app.domain.Difficulty
import com.leetcked.app.domain.LeetCodeError
import com.leetcked.app.domain.LeetCodeErrorKind
import com.leetcked.app.domain.LeetCodeProfile
import com.leetcked.app.domain.MutableClock
import com.leetcked.app.domain.ProfileResult
import com.leetcked.app.domain.SubmissionResult
import java.net.InetAddress
import java.net.UnknownHostException
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LeetCodeGraphQlTest {
    private val server = MockWebServer()
    private val now = Instant.parse("2026-12-28T12:00:00Z")
    private val clock = MutableClock(now)
    private lateinit var client: LeetCodeGraphQl

    @Before fun start() {
        server.start()
        client = LeetCodeGraphQl(clock, server.url("/graphql"))
    }

    @After fun shutdown() {
        server.shutdown()
    }

    @Test fun decodesProfileAndMakesTypedPostRequest() = runTest {
        json(
            """{"data":{"matchedUser":{"username":"Coder","submitStatsGlobal":{"acSubmissionNum":[
                {"difficulty":"All","count":30},{"difficulty":"Easy","count":14},
                {"difficulty":"Medium","count":11},{"difficulty":"Hard","count":5}
            ]}}}}""",
        )
        assertEquals(ProfileResult.Success(LeetCodeProfile("Coder", 30, 14, 11, 5)), client.lookupProfile("coder"))
        val request = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("POST", request.method)
        assertEquals("/graphql", request.path)
        assertTrue(request.getHeader("Content-Type")!!.startsWith("application/json"))
        assertNull(request.getHeader("Cookie"))
        assertNull(request.getHeader("Authorization"))
        val payload = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("getUserProfile", payload.getValue("operationName").jsonPrimitive.content)
        assertEquals("coder", payload.getValue("variables").jsonObject.getValue("username").jsonPrimitive.content)
        assertTrue(!payload.getValue("query").jsonPrimitive.content.contains("realName"))
    }

    @Test fun sortsValidSubmissionsAndSkipsBadFields() = runTest {
        json(
            """{"data":{"recentAcSubmissionList":[
                {"id":"001","title":"Older","titleSlug":"older","timestamp":"1798459200"},
                {"id":"004","title":"Broken","titleSlug":"broken","timestamp":"not-an-epoch"},
                {"id":"009","title":"Newest","titleSlug":"newest","timestamp":"1798459900"},
                {"id":"008","title":null,"titleSlug":"missing-title","timestamp":"1798459900"},
                {"id":"007","title":"Bad slug","titleSlug":"../other","timestamp":"1798459900"},
                {"id":"006","title":"Missing timestamp","titleSlug":"missing-timestamp"},
                {"id":"005","title":"Overflow","titleSlug":"overflow","timestamp":"9223372036854775807"}
            ]}}""",
        )
        val response = client.recentSubmissions("coder") as SubmissionResult.Success
        assertEquals(listOf("009", "001"), response.submissions.map { it.id })
        assertEquals(Instant.ofEpochSecond(1798459900), response.submissions.first().submittedAt)
    }

    @Test fun mapsMissingUsernameFromExplicitNullProfile() = runTest {
        json("""{"data":{"matchedUser":null}}""")
        assertEquals(ProfileResult.Failure(LeetCodeError(LeetCodeErrorKind.INVALID_USERNAME)), client.lookupProfile("coder"))
    }

    @Test fun missingSchemaIsUnexpected() = runTest {
        json("""{"data":{}}""")
        assertEquals(ProfileResult.Failure(LeetCodeError(LeetCodeErrorKind.UNEXPECTED)), client.lookupProfile("coder"))
    }

    @Test fun nullableAndMalformedOptionalStatsDoNotPreventProfileValidation() = runTest {
        json("""{"data":{"matchedUser":{"username":"coder","submitStatsGlobal":null}}}""")
        json("""{"data":{"matchedUser":{"username":"coder","submitStatsGlobal":{"acSubmissionNum":{}}}}}""")
        repeat(2) {
            assertEquals(ProfileResult.Success(LeetCodeProfile("coder")), client.lookupProfile("coder"))
        }
    }

    @Test fun emptyAcceptedHistoryIsAnEmptySuccess() = runTest {
        json("""{"data":{"recentAcSubmissionList":[]}}""")
        assertEquals(SubmissionResult.Success(emptyList()), client.recentSubmissions("coder"))
    }

    @Test fun nullAcceptedHistoryIsAProfileAvailabilityFailure() = runTest {
        json("""{"data":{"recentAcSubmissionList":null}}""")
        assertEquals(LeetCodeErrorKind.PROFILE_UNAVAILABLE, problem())
    }

    @Test fun whollyMalformedHistoryIsUnexpected() = runTest {
        json("""{"data":{"recentAcSubmissionList":[{"id":"1","title":"A","titleSlug":"a","timestamp":"bad"},null]}}""")
        assertEquals(LeetCodeErrorKind.UNEXPECTED, problem())
    }

    @Test fun graphQlErrorsWithHttp200AreNotSuccess() = runTest {
        json("""{"data":{"recentAcSubmissionList":[]},"errors":[{"message":"Unexpected failure"}]}""")
        assertEquals(LeetCodeErrorKind.GRAPHQL, problem())
    }

    @Test fun privateProfileErrorRemainsDistinctFromAbsentUsername() = runTest {
        json("""{"data":{"matchedUser":null},"errors":[{"message":"Forbidden","extensions":{"code":"PROFILE_PRIVATE"}}]}""")
        val result = client.lookupProfile("coder") as ProfileResult.Failure
        assertEquals(LeetCodeErrorKind.PROFILE_UNAVAILABLE, result.error.kind)
    }

    @Test fun badRequestIsAnUnexpectedResponse() = runTest {
        server.enqueue(MockResponse().setResponseCode(400))
        assertEquals(LeetCodeErrorKind.UNEXPECTED, problem())
    }

    @Test fun unauthorizedAndForbiddenAreAvailabilityFailures() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(403))
        repeat(2) { assertEquals(LeetCodeErrorKind.PROFILE_UNAVAILABLE, problem()) }
    }

    @Test fun endpointFailureIsServerError() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        assertEquals(LeetCodeErrorKind.SERVER, problem())
    }

    @Test fun secondsRetryAfterPreventsRequestsUntilTheDeadline() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "12"))
        json("""{"data":{"recentAcSubmissionList":[]}}""")
        val first = client.recentSubmissions("coder") as SubmissionResult.Failure
        assertEquals(LeetCodeError(LeetCodeErrorKind.RATE_LIMITED, now.plusSeconds(12)), first.error)
        assertEquals(LeetCodeErrorKind.RATE_LIMITED, problem())
        assertEquals(1, server.requestCount)
        clock.now = now.plusSeconds(12)
        assertEquals(SubmissionResult.Success(emptyList()), client.recentSubmissions("coder"))
        assertEquals(2, server.requestCount)
    }

    @Test fun absoluteRetryAfterIsParsedAsAnInstant() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "Mon, 28 Dec 2026 12:01:00 GMT"))
        val result = client.recentSubmissions("coder") as SubmissionResult.Failure
        assertEquals(now.plusSeconds(60), result.error.retryAt)
    }

    @Test fun requestTimeoutHasDedicatedFailure() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val short = OkHttpClient.Builder()
            .readTimeout(80, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
        val result = LeetCodeGraphQl(clock, server.url("/graphql"), short).recentSubmissions("coder") as SubmissionResult.Failure
        assertEquals(LeetCodeErrorKind.TIMEOUT, result.error.kind)
    }

    @Test fun offlineDnsFailureDoesNotSayUsernameIsInvalid() = runTest {
        val offlineDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = throw UnknownHostException("offline test")
        }
        val offline = OkHttpClient.Builder().dns(offlineDns).proxy(java.net.Proxy.NO_PROXY).build()
        val target = "https://leetcode.invalid/graphql".toHttpUrl()
        val result = LeetCodeGraphQl(clock, target, offline).lookupProfile("coder") as ProfileResult.Failure
        assertEquals(LeetCodeErrorKind.OFFLINE, result.error.kind)
    }

    @Test fun invalidJsonAndEmptyBodyAreUnexpected() = runTest {
        json("""{"data":{""")
        json("")
        repeat(2) { assertEquals(LeetCodeErrorKind.UNEXPECTED, problem()) }
    }

    @Test fun cancellationCancelsTheUnderlyingHttpCall() = runTest {
        val canceled = CountDownLatch(1)
        val timeoutClient = OkHttpClient.Builder().eventListener(object : EventListener() {
            override fun canceled(call: Call) {
                canceled.countDown()
            }
        }).build()
        val source = LeetCodeGraphQl(clock, server.url("/graphql"), timeoutClient)
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val pending = async(Dispatchers.IO) { source.recentSubmissions("coder") }
        assertNotNull(withContext(Dispatchers.IO) { server.takeRequest(2, TimeUnit.SECONDS) })
        pending.cancelAndJoin()
        assertTrue(canceled.await(1, TimeUnit.SECONDS))
    }

    @Test fun invalidInputMakesNoRequest() = runTest {
        val result = client.lookupProfile("invalid name") as ProfileResult.Failure
        assertEquals(LeetCodeErrorKind.INVALID_INPUT, result.error.kind)
        assertEquals(0, server.requestCount)
    }

    @Test fun optionalDifficultyIsParsedAndUnavailableDifficultyIsIgnored() = runTest {
        json("""{"data":{"question":{"difficulty":"Medium"}}}""")
        json("""{"data":{"question":null}}""")
        assertEquals(Difficulty.MEDIUM, client.lookupDifficulty("some-problem"))
        assertNull(client.lookupDifficulty("some-problem"))
    }

    private fun json(body: String) = server.enqueue(
        MockResponse().setHeader("Content-Type", "application/json").setBody(body),
    )

    private suspend fun problem() = (client.recentSubmissions("coder") as SubmissionResult.Failure).error.kind
}
