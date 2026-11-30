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

package org.scrollia.app.api.models

import androidx.annotation.Keep
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One language edition of a catalog work (a single Gutenberg / Scrollia id).
 * The API groups editions into works: /books returns one entry per work
 * and carries the language variants in [Book.editions].
 *
 * Provenance (`origin`, `process`, `human_reviewed`) drives the detail
 * notice under the download button (docs/DESIGN.md §24.1).
 */
@Keep
@Serializable
data class Edition(
    @SerialName("id")
    val id: Int,
    @SerialName("title")
    val title: String,
    @SerialName("languages")
    val languages: List<String>,
    @SerialName("download_count")
    val downloadCount: Int = 0,
    @SerialName("formats")
    val formats: Formats,
    @SerialName("origin")
    val origin: String? = null,
    /** `ai-assisted`, `human`, or absent for historical editions. */
    @SerialName("process")
    val process: String? = null,
    @SerialName("human_reviewed")
    val humanReviewed: Boolean? = null,
    @SerialName("translators")
    val translators: List<Translator> = emptyList(),
    @SerialName("source")
    val source: String? = null,
    @SerialName("source_url")
    val sourceUrl: String? = null,
)

/** True when this edition is a Scrollia AI translation (reviewed or not). */
fun Edition.isAiTranslation(): Boolean =
    !process.isNullOrBlank() && process != "human"
