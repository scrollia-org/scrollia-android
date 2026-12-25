/**
 * Copyright (c) [2022 - Present] Stɑrry Shivɑm
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.scrollia.app.api

import android.content.Context
import android.util.Log
import org.scrollia.app.BuildConfig
import org.scrollia.app.api.models.BookSet
import org.scrollia.app.api.models.CategoryInfo
import org.scrollia.app.api.models.ExtraInfo
import org.scrollia.app.api.models.SiteInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume


/**
 * This class is responsible for handling all the API requests related to books.
 * It uses OkHttp for making network requests and kotlinx.serialization for parsing JSON responses.
 * @param context The context of the application.
 *
 * Do not use this class directly. Use the [BookAPI] instance from dependency injection.
 */
class BookAPI(context: Context) {

    private companion object {
        const val TAG = "BookAPI"
    }

    // Scrollia backend for the curated public-domain catalog.
    private val apiUrl = "https://api.scrollia.org"

    private val okHttpClient by lazy {
        // Create an OkHttpClient with a cache and a network interceptor.
        val okHttpBuilder = OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(100, TimeUnit.SECONDS)
            .cache(Cache(File(context.cacheDir, "http-cache"), CacheInterceptor.CACHE_SIZE))
            .addNetworkInterceptor(CacheInterceptor())

        // Add logging interceptor if in debug mode.
        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            okHttpBuilder.addInterceptor(logging)
        }
        // Finally build the OkHttpClient.
        okHttpBuilder.build()
    }

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Fetches a page of catalog books.
     * @param languages ISO codes to include (empty = all). Joined as `languages=es,en`.
     * @param sort API sort: popular | title | author | added (same as GET /books).
     */
    suspend fun getAllBooks(
        page: Long,
        languages: Set<String> = emptySet(),
        topic: String? = null,
        sort: String = "popular"
    ): Result<BookSet> {
        var url = "$apiUrl/books?page=$page&sort=$sort"
        if (languages.isNotEmpty()) {
            url += "&languages=${languages.joinToString(",")}"
        }
        if (!topic.isNullOrEmpty()) {
            url += "&topic=$topic"
        }
        return getBooks(url)
    }

    /** Catalog languages and work count from GET /site. */
    suspend fun getSite(): Result<SiteInfo> = get("$apiUrl/site", SiteInfo.serializer())

    /**
     * Anonymous open beacon for “most read” (GET /reads/{id}).
     * Fire-and-forget: failures are ignored; never blocks reading.
     */
    fun recordRead(editionId: Int) {
        if (editionId <= 0) return
        val request = Request.Builder()
            .get()
            .url("$apiUrl/reads/$editionId")
            .header("Cache-Control", "no-store")
            .build()
        okHttpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.d(TAG, "read beacon failed for $editionId: ${e.message}")
            }

            override fun onResponse(call: Call, response: Response) {
                response.close()
            }
        })
    }

    /**
     * This function searches for books based on the query provided.
     * @param query The query to search for.
     * @return A Result object containing the BookSet if the request was successful, or an exception if it failed.
     */
    suspend fun searchBooks(query: String): Result<BookSet> {
        return getBooks("$apiUrl/books?search=${encode(query)}")
    }

    /**
     * This function fetches a book by its ID.
     * @param bookId The ID of the book to fetch.
     * @return A Result object containing the BookSet if the request was successful, or an exception if it failed.
     */
    suspend fun getBookById(bookId: String): Result<BookSet> {
        return getBooks("$apiUrl/books?ids=$bookId")
    }

    /**
     * Fetches the list of book categories with their book counts from the Scrollia backend.
     * Failures keep their kind: [IOException] when the server could not be reached,
     * [HttpStatusException] (404 on backends without the endpoint) or
     * [MalformedResponseException] otherwise.
     */
    suspend fun getCategories(
        languages: Set<String> = emptySet()
    ): Result<List<CategoryInfo>> {
        var url = "$apiUrl/categories"
        if (languages.isNotEmpty()) {
            url += "?languages=${languages.joinToString(",")}"
        }
        return get(url, ListSerializer(CategoryInfo.serializer()))
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private suspend fun getBooks(url: String): Result<BookSet> =
        get(url, BookSet.serializer()) { response, bookSet ->
            bookSet.copy(isCached = response.cacheResponse != null)
        }

    /** Cancelling the caller cancels the HTTP call. */
    private suspend fun <T> get(
        url: String,
        serializer: KSerializer<T>,
        decorate: (Response, T) -> T = { _, value -> value }
    ): Result<T> = suspendCancellableCoroutine { continuation ->
        val call = okHttpClient.newCall(Request.Builder().get().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resume(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                val result = response.use {
                    if (!it.isSuccessful) {
                        Result.failure(HttpStatusException(it.code))
                    } else {
                        try {
                            Result.success(
                                decorate(it, json.decodeFromString(serializer, it.body.string()))
                            )
                        } catch (exc: IOException) {
                            Result.failure(exc)
                        } catch (exc: Exception) {
                            Result.failure(MalformedResponseException(exc))
                        }
                    }
                }
                if (continuation.isActive) continuation.resume(result)
            }
        })
    }

    // Fetches extra info (cover image, page count, description) for a book
    // from the Scrollia backend, which proxies/enriches metadata server-side
    // so no third-party API key ships inside the APK.
    suspend fun getExtraInfo(bookName: String): ExtraInfo? =
        get("$apiUrl/extra-info?title=${encode(bookName)}", ExtraInfo.serializer()) { response, info ->
            info.copy(isCached = response.cacheResponse != null)
        }.getOrNull()?.takeUnless {
            // Treat an all-empty payload as "no data".
            it.coverImage.isEmpty() && it.pageCount == 0 && it.description.isEmpty()
        }
}
