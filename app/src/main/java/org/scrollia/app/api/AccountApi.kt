package org.scrollia.app.api

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.scrollia.app.api.models.Account
import org.scrollia.app.api.models.AccountBook
import org.scrollia.app.api.models.AccountBooks
import org.scrollia.app.api.models.AccountKey
import org.scrollia.app.api.models.BlockedReaders
import org.scrollia.app.api.models.CommentPage
import org.scrollia.app.api.models.CommentVote
import org.scrollia.app.api.models.OwnComments
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The API said no. [reason] is its machine-readable cause ("key", "rules"…), if any. */
class AccountRefused(val status: Int, val reason: String?) : Exception("Refused: $status $reason")

/**
 * Accounts and comments. Its own client, apart from [BookAPI]: the key is the whole identity
 * of the reader, so it must never reach a log, a disk cache or, through a redirect, another
 * server.
 *
 * Every call throws [AccountRefused], [IOException] when the server could not be reached, or
 * [MalformedResponseException].
 */
class AccountApi(private val baseUrl: String) {

    private val client = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun create(): String = call("POST", "account", AccountKey.serializer(), null).key

    suspend fun account(key: String): Account = call("GET", "account", Account.serializer(), key)

    suspend fun setAvatar(key: String, avatar: String): Account =
        call("PUT", "account", Account.serializer(), key, buildJsonObject { put("avatar", avatar) })

    suspend fun rollName(key: String): Account =
        call("POST", "account/name", Account.serializer(), key)

    suspend fun acceptRules(key: String): Account =
        call("PUT", "account/rules", Account.serializer(), key)

    suspend fun delete(key: String) {
        call("DELETE", "account", JsonElement.serializer(), key)
    }

    /** Everything the service stores about the reader, as readable JSON. */
    suspend fun export(key: String): String {
        val data = call("GET", "account/export", JsonElement.serializer(), key)
        return Json { prettyPrint = true }.encodeToString(JsonElement.serializer(), data)
    }

    /** Sends [positions] and returns those of every device; the latest reading wins. */
    suspend fun syncBooks(key: String, positions: List<AccountBook>): List<AccountBook> =
        call("PUT", "account/books", AccountBooks.serializer(), key, buildJsonObject {
            putJsonArray("books") {
                positions.forEach {
                    addJsonObject {
                        put("edition", it.edition)
                        // The web counts paragraphs; with 0 it finds the place by the fraction.
                        put("block", 0)
                        put("fraction", it.fraction)
                        put("at", it.at)
                    }
                }
            }
        }).books

    suspend fun ownComments(key: String) =
        call("GET", "account/comments", OwnComments.serializer(), key).comments

    suspend fun blocked(key: String) =
        call("GET", "account/blocked", BlockedReaders.serializer(), key).blocked

    suspend fun unblock(key: String, name: String) =
        call("DELETE", "account/blocked/$name", BlockedReaders.serializer(), key).blocked

    suspend fun comments(workId: Int, key: String?, before: Long? = null): CommentPage =
        call("GET", "works/$workId/comments", CommentPage.serializer(), key, before = before)

    suspend fun comment(workId: Int, key: String, text: String): CommentPage =
        call("POST", "works/$workId/comments", CommentPage.serializer(), key,
            buildJsonObject { put("text", text) })

    suspend fun deleteComment(key: String, id: Long) {
        call("DELETE", "comments/$id", JsonElement.serializer(), key)
    }

    suspend fun vote(key: String, id: Long, value: Int): CommentVote =
        call("PUT", "comments/$id/vote", CommentVote.serializer(), key,
            buildJsonObject { put("value", value) })

    suspend fun reportComment(id: Long) {
        call("POST", "comments/$id/report", JsonElement.serializer(), null)
    }

    suspend fun reportReader(commentId: Long) {
        call("POST", "comments/$commentId/report-reader", JsonElement.serializer(), null)
    }

    suspend fun blockReader(key: String, commentId: Long) {
        call("POST", "comments/$commentId/block", JsonElement.serializer(), key)
    }

    private suspend fun <T> call(
        method: String,
        path: String,
        result: DeserializationStrategy<T>,
        key: String?,
        body: JsonObject? = null,
        before: Long? = null,
    ): T = suspendCancellableCoroutine { continuation ->
        val url = baseUrl.toHttpUrl().newBuilder().addPathSegments(path)
            .apply { before?.let { addQueryParameter("before", it.toString()) } }
            .build()
        val payload = (body?.toString() ?: "").toRequestBody(JSON)
            .takeIf { body != null || method == "POST" || method == "PUT" }
        val request = Request.Builder().url(url).method(method, payload)
            .apply { key?.let { header("Authorization", "Bearer $it") } }
            .build()
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val outcome = response.use {
                    runCatching {
                        val text = it.body.string()
                        if (!it.isSuccessful) throw AccountRefused(it.code, reason(text))
                        try {
                            json.decodeFromString(result, text)
                        } catch (exc: IllegalArgumentException) {
                            throw MalformedResponseException(exc)
                        }
                    }
                }
                if (!continuation.isActive) return
                outcome.fold(continuation::resume, continuation::resumeWithException)
            }
        })
    }

    private fun reason(text: String): String? = runCatching {
        (json.parseToJsonElement(text).jsonObject["detail"] as? JsonPrimitive)?.jsonPrimitive?.content
    }.getOrNull()

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
