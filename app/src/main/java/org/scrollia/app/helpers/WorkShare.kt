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

package org.scrollia.app.helpers

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import org.scrollia.app.R

/**
 * Share a curated Scrollia work page (docs/DESIGN.md §22 / §23).
 * Links go to book.html with an edition or work id — never Gutenberg.
 * Imported EPUBs have no public page: share the file instead.
 */
object WorkShare {
    private const val PAGE = "https://scrollia.org/book.html"

    fun url(editionOrWorkId: Int, language: String? = null): String {
        val builder = Uri.parse(PAGE).buildUpon()
            .appendQueryParameter("id", editionOrWorkId.toString())
        val lang = language?.substringBefore('-')?.takeIf { it.isNotBlank() }
        if (lang != null) builder.appendQueryParameter("lang", lang)
        return builder.build().toString()
    }

    fun share(
        context: Context,
        title: String,
        author: String?,
        editionOrWorkId: Int,
        language: String? = null,
    ) {
        val link = url(editionOrWorkId, language)
        val body = if (author.isNullOrBlank() || isAnonymous(author)) {
            context.getString(R.string.share_book_anonymous, title, link)
        } else {
            context.getString(R.string.share_book, title, author, link)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.share))
        )
    }

    /** Share an imported EPUB as a file (no Scrollia work page exists). */
    fun shareFile(context: Context, file: File, title: String) {
        if (!file.isFile) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/epub+zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.share))
        )
    }

    private fun isAnonymous(author: String): Boolean =
        author.equals("Anonymous", ignoreCase = true) ||
            author.equals("Anónimo", ignoreCase = true) ||
            author.equals("Anonyme", ignoreCase = true)
}
