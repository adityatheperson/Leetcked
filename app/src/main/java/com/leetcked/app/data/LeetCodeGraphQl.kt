package com.leetcked.app.data

import com.leetcked.app.domain.Difficulty
import com.leetcked.app.domain.LeetCodeError
import com.leetcked.app.domain.LeetCodeErrorKind
import com.leetcked.app.domain.LeetCodeProfile
import com.leetcked.app.domain.LeetCodeSource
import com.leetcked.app.domain.ProfileResult
import com.leetcked.app.domain.Submission
import com.leetcked.app.domain.SubmissionResult
import com.leetcked.app.domain.isProblemSlug
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.time.Clock
import java.time.DateTimeException
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

private val UsernamePattern = Regex("[A-Za-z0-9_-]{1,50}")

internal fun validUsername(username: String): Boolean = UsernamePattern.matches(username)

class LeetCodeGraphQl(
    private val clock: Clock,
    private val endpoint: HttpUrl = "https://leetcode.com/graphql".toHttpUrl(),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .build(),
) : LeetCodeSource {
    private val json = Json { ignoreUnknownKeys = true }
    private val retryUntil = AtomicReference(Instant.EPOCH)

    override suspend fun lookupProfile(username: String): ProfileResult = try {
        validateInput(username)
        val payload = json.encodeToString(GraphQlRequest("getUserProfile", ProfileQuery, ProfileVariables(username)))
        when (val user = request(payload, "matchedUser")) {
            JsonNull -> ProfileResult.Failure(LeetCodeError(LeetCodeErrorKind.INVALID_USERNAME))
            else -> {
                val profile = json.decodeFromJsonElement(ProfileDto.serializer(), user)
                if (!validUsername(profile.username) || !profile.username.equals(username, ignoreCase = true)) {
                    throw ApiException(LeetCodeError(LeetCodeErrorKind.UNEXPECTED))
                }
                val details = profile.submitStatsGlobal?.let {
                    try {
                        json.decodeFromJsonElement(StatsDto.serializer(), it)
                    } catch (_: SerializationException) {
                        null
                    }
                }
                val counts = details?.acSubmissionNum.orEmpty()
                    .mapNotNull { row ->
                        val label = row?.difficulty?.lowercase(Locale.ROOT) ?: return@mapNotNull null
                        val count = row.count?.takeIf { it >= 0 } ?: return@mapNotNull null
                        label to count
                    }.toMap()
                ProfileResult.Success(
                    LeetCodeProfile(profile.username, counts["all"], counts["easy"], counts["medium"], counts["hard"]),
                )
            }
        }
    } catch (error: ApiException) {
        ProfileResult.Failure(error.details)
    } catch (_: SerializationException) {
        ProfileResult.Failure(LeetCodeError(LeetCodeErrorKind.UNEXPECTED))
    }

    override suspend fun recentSubmissions(username: String): SubmissionResult = try {
        validateInput(username)
        val payload = json.encodeToString(
            GraphQlRequest("recentAcSubmissions", AcceptedQuery, AcceptedVariables(username, 20)),
        )
        when (val data = request(payload, "recentAcSubmissionList")) {
            JsonNull -> SubmissionResult.Failure(LeetCodeError(LeetCodeErrorKind.PROFILE_UNAVAILABLE))
            is JsonArray -> {
                val submissions = data.mapNotNull(::parseSubmission)
                    .sortedByDescending(Submission::submittedAt)
                if (data.isNotEmpty() && submissions.isEmpty()) {
                    SubmissionResult.Failure(LeetCodeError(LeetCodeErrorKind.UNEXPECTED))
                } else {
                    SubmissionResult.Success(submissions)
                }
            }
            else -> SubmissionResult.Failure(LeetCodeError(LeetCodeErrorKind.UNEXPECTED))
        }
    } catch (error: ApiException) {
        SubmissionResult.Failure(error.details)
    } catch (_: SerializationException) {
        SubmissionResult.Failure(LeetCodeError(LeetCodeErrorKind.UNEXPECTED))
    }

    /** Optional enrichment. Failures leave an otherwise valid submission unchanged. */
    internal suspend fun lookupDifficulty(titleSlug: String): Difficulty? {
        if (!isProblemSlug(titleSlug)) return null
        return try {
            val payload = json.encodeToString(GraphQlRequest("GetQuestion", QuestionQuery, QuestionVariables(titleSlug)))
            val question = json.decodeFromJsonElement(QuestionDto.serializer(), request(payload, "question"))
            Difficulty.entries.firstOrNull { it.name.equals(question.difficulty, ignoreCase = true) }
        } catch (_: ApiException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    private fun parseSubmission(element: JsonElement): Submission? {
        val value = try {
            json.decodeFromJsonElement(SubmissionDto.serializer(), element)
        } catch (_: SerializationException) {
            return null
        }
        val id = value.id?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val title = value.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val slug = value.titleSlug?.takeIf(::isProblemSlug) ?: return null
        val seconds = value.timestamp?.toLongOrNull()?.takeIf { it >= 0 } ?: return null
        val time = try {
            Instant.ofEpochSecond(seconds)
        } catch (_: DateTimeException) {
            return null
        }
        return Submission(id, title, slug, time)
    }

    private suspend fun request(payload: String, field: String): JsonElement {
        val blockedUntil = retryUntil.get()
        if (clock.instant() < blockedUntil) {
            throw ApiException(LeetCodeError(LeetCodeErrorKind.RATE_LIMITED, blockedUntil))
        }

        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        val response = try {
            client.newCall(request).awaitBody()
        } catch (_: SocketTimeoutException) {
            throw ApiException(LeetCodeError(LeetCodeErrorKind.TIMEOUT))
        } catch (_: InterruptedIOException) {
            throw ApiException(LeetCodeError(LeetCodeErrorKind.TIMEOUT))
        } catch (_: IOException) {
            throw ApiException(LeetCodeError(LeetCodeErrorKind.OFFLINE))
        }

        when (response.code) {
            429 -> {
                val now = clock.instant()
                val until = retryAfter(response.retryAfter, now)
                val deadline = retryUntil.updateAndGet { maxOf(it, until) }
                throw ApiException(LeetCodeError(LeetCodeErrorKind.RATE_LIMITED, deadline))
            }
            401, 403, 451 -> throw ApiException(LeetCodeError(LeetCodeErrorKind.PROFILE_UNAVAILABLE))
            in 500..599 -> throw ApiException(LeetCodeError(LeetCodeErrorKind.SERVER))
        }
        if (response.code !in 200..299 || response.body.isNullOrBlank()) {
            throw ApiException(LeetCodeError(LeetCodeErrorKind.UNEXPECTED))
        }

        val envelope = json.decodeFromString<GraphQlEnvelope>(response.body)
        if (!envelope.errors.isNullOrEmpty()) {
            val unavailable = envelope.errors.any {
                val code = it.extensions?.code
                code in setOf("FORBIDDEN", "UNAUTHENTICATED", "PROFILE_PRIVATE", "PROFILE_UNAVAILABLE") ||
                    it.message?.contains("private profile", ignoreCase = true) == true
            }
            val kind = if (unavailable) LeetCodeErrorKind.PROFILE_UNAVAILABLE else LeetCodeErrorKind.GRAPHQL
            throw ApiException(LeetCodeError(kind))
        }
        return envelope.data?.get(field) ?: throw ApiException(LeetCodeError(LeetCodeErrorKind.UNEXPECTED))
    }

    private fun validateInput(username: String) {
        if (!validUsername(username)) throw ApiException(LeetCodeError(LeetCodeErrorKind.INVALID_INPUT))
    }
}

private suspend fun Call.awaitBody(): HttpResult = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            try {
                val result = response.use { value ->
                    val body = if (value.isSuccessful) {
                        // Bound the body before decoding even when content length is unknown.
                        val peek = value.peekBody(MaxResponseBytes + 1)
                        if (peek.contentLength() <= MaxResponseBytes) peek.string() else null
                    } else null
                    HttpResult(value.code, value.header("Retry-After"), body)
                }
                continuation.resume(result)
            } catch (error: IOException) {
                continuation.resumeWithException(error)
            }
        }
    })
}

private fun retryAfter(header: String?, now: Instant): Instant {
    val fallback = now.plusSeconds(60)
    val value = header?.trim() ?: return fallback
    val seconds = value.toLongOrNull()
    if (seconds != null && seconds >= 0) {
        return try {
            now.plusSeconds(seconds)
        } catch (_: DateTimeException) {
            Instant.MAX
        } catch (_: ArithmeticException) {
            Instant.MAX
        }
    }
    return try {
        maxOf(now, ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant())
    } catch (_: DateTimeException) {
        fallback
    }
}

private data class HttpResult(val code: Int, val retryAfter: String?, val body: String?)
private class ApiException(val details: LeetCodeError) : Exception()

@Serializable
private data class GraphQlRequest<T>(val operationName: String, val query: String, val variables: T)

@Serializable
private data class ProfileVariables(val username: String)

@Serializable
private data class AcceptedVariables(val username: String, val limit: Int)

@Serializable
private data class QuestionVariables(val titleSlug: String)

@Serializable
private data class GraphQlEnvelope(val data: JsonObject? = null, val errors: List<GraphQlErrorDto>? = null)

@Serializable
private data class GraphQlErrorDto(val message: String? = null, val extensions: GraphQlExtensions? = null)

@Serializable
private data class GraphQlExtensions(val code: String? = null)

@Serializable
private data class ProfileDto(val username: String, val submitStatsGlobal: JsonElement? = null)

@Serializable
private data class StatsDto(val acSubmissionNum: List<CountDto?>? = null)

@Serializable
private data class CountDto(val difficulty: String? = null, val count: Int? = null)

@Serializable
private data class SubmissionDto(
    val id: String? = null,
    val title: String? = null,
    val titleSlug: String? = null,
    val timestamp: String? = null,
)

@Serializable
private data class QuestionDto(val difficulty: String? = null)

private const val MaxResponseBytes = 256L * 1024

private val ProfileQuery = """
    query getUserProfile(${'$'}username: String!) {
        matchedUser(username: ${'$'}username) {
            username
            submitStatsGlobal { acSubmissionNum { difficulty count } }
        }
    }
""".trimIndent()

private val AcceptedQuery = """
    query recentAcSubmissions(${'$'}username: String!, ${'$'}limit: Int!) {
        recentAcSubmissionList(username: ${'$'}username, limit: ${'$'}limit) {
            id
            title
            titleSlug
            timestamp
        }
    }
""".trimIndent()

private val QuestionQuery = """
    query GetQuestion(${'$'}titleSlug: String!) {
        question(titleSlug: ${'$'}titleSlug) { difficulty }
    }
""".trimIndent()
