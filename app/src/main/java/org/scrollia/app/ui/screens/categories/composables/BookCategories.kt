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

package org.scrollia.app.ui.screens.categories.composables

import org.scrollia.app.R

/** Genre names in the interface language, keyed by the category id of the Scrollia API. */
object BookCategories {
    private val names = mapOf(
        "animal" to R.string.category_animal,
        "children" to R.string.category_children,
        "classics" to R.string.category_classics,
        "countries" to R.string.category_countries,
        "crime" to R.string.category_crime,
        "education" to R.string.category_education,
        "fiction" to R.string.category_fiction,
        "geography" to R.string.category_geography,
        "history" to R.string.category_history,
        "literature" to R.string.category_literature,
        "law" to R.string.category_law,
        "music" to R.string.category_music,
        "periodicals" to R.string.category_periodicals,
        "psychology" to R.string.category_psychology,
        "philosophy" to R.string.category_philosophy,
        "religion" to R.string.category_religion,
        "romance" to R.string.category_romance,
        "science" to R.string.category_science,
    )

    fun getNameRes(category: String): Int = names[category] ?: R.string.category_animal
}
