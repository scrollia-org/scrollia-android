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

/**
 * The API appends the synopsis attribution as its last paragraph
 * (`ATTRIBUTION` / `ATTRIBUTION_OWN_AI`). Wikipedia stays as a footer;
 * own AI becomes the §24.1 mark beside the heading.
 */
data class SynopsisParts(
    val body: String,
    val attribution: String,
    val ai: Boolean,
)

private val SYNOPSIS_NOTE = Regex(
    "^(?:(?:Source|Fuente): Wikipedia .*|Synopsis written with AI\\.|Sinopsis redactada con IA\\.)$"
)
private val AI_SYNOPSIS_NOTE = Regex(
    "^(?:Synopsis written with AI\\.|Sinopsis redactada con IA\\.)$"
)

fun splitSynopsisNote(description: String): SynopsisParts {
    val body = description.substringBeforeLast("\n\n", missingDelimiterValue = "")
    val last = description.substringAfterLast("\n\n").trim()
    return if (body.isNotBlank() && SYNOPSIS_NOTE.matches(last)) {
        val ai = AI_SYNOPSIS_NOTE.matches(last)
        SynopsisParts(
            body = body.trim(),
            attribution = if (ai) "" else last,
            ai = ai,
        )
    } else {
        SynopsisParts(body = description.trim(), attribution = "", ai = false)
    }
}
