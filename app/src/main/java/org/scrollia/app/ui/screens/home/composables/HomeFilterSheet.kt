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

package org.scrollia.app.ui.screens.home.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.scrollia.app.R
import org.scrollia.app.api.models.CategoryInfo
import org.scrollia.app.helpers.book.BookLanguage
import org.scrollia.app.helpers.weakHapticFeedback
import org.scrollia.app.ui.screens.categories.composables.BookCategories
import org.scrollia.app.ui.screens.home.viewmodels.SortOption
import org.scrollia.app.ui.theme.frauncesFont
import org.scrollia.app.ui.theme.interFont

/**
 * Catalog filters. Languages are multi-select chips (selected only + Add menu)
 * so the sheet stays calm as the catalog gains languages; genre and sort use
 * the same chip language. Apply/Clear sit on a sticky footer.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeFilterSheet(
    showSheet: MutableState<Boolean>,
    currentLanguages: Set<String>,
    currentGenre: String?,
    currentSort: SortOption,
    languageOptions: List<BookLanguage>,
    genreOptions: List<CategoryInfo>?,
    onApply: (Set<String>, String?, SortOption) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current

    if (showSheet.value) {
        var selectedLanguages by remember { mutableStateOf(currentLanguages) }
        var genre by remember { mutableStateOf(currentGenre) }
        var sort by remember { mutableStateOf(currentSort) }
        var addLanguageOpen by remember { mutableStateOf(false) }

        fun dismiss() {
            coroutineScope.launch {
                sheetState.hide()
                delay(300)
                showSheet.value = false
            }
        }

        ModalBottomSheet(
            sheetState = sheetState,
            onDismissRequest = { dismiss() }
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        text = stringResource(id = R.string.filter_sheet_title),
                        textAlign = TextAlign.Center,
                        fontFamily = frauncesFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    FilterSectionHeader(titleRes = R.string.filter_section_language)
                    LanguageChips(
                        selected = selectedLanguages,
                        options = languageOptions,
                        addMenuOpen = addLanguageOpen,
                        onAddMenuOpenChange = { addLanguageOpen = it },
                        onChange = { next ->
                            if (next != selectedLanguages) genre = null
                            selectedLanguages = next
                        }
                    )

                    if (genreOptions != null) {
                        FilterSectionHeader(titleRes = R.string.filter_section_genre)
                        ChipRow {
                            FilterChip(
                                selected = genre == null,
                                onClick = { genre = null },
                                label = {
                                    Text(
                                        stringResource(id = R.string.filter_option_all),
                                        fontFamily = interFont
                                    )
                                }
                            )
                            genreOptions.forEach { option ->
                                FilterChip(
                                    selected = genre == option.category,
                                    onClick = { genre = option.category },
                                    label = {
                                        Text(
                                            text = stringResource(
                                                id = BookCategories.getNameRes(option.category)
                                            ) + " · ${option.count}",
                                            fontFamily = interFont
                                        )
                                    }
                                )
                            }
                        }
                    }

                    FilterSectionHeader(titleRes = R.string.filter_section_sort)
                    ChipRow {
                        FilterChip(
                            selected = sort == SortOption.POPULARITY,
                            onClick = { sort = SortOption.POPULARITY },
                            label = {
                                Text(
                                    stringResource(id = R.string.filter_sort_popularity),
                                    fontFamily = interFont
                                )
                            }
                        )
                        FilterChip(
                            selected = sort == SortOption.ADDED,
                            onClick = { sort = SortOption.ADDED },
                            label = {
                                Text(
                                    stringResource(id = R.string.filter_sort_added),
                                    fontFamily = interFont
                                )
                            }
                        )
                        FilterChip(
                            selected = sort == SortOption.TITLE,
                            onClick = { sort = SortOption.TITLE },
                            label = {
                                Text(
                                    stringResource(id = R.string.filter_sort_title),
                                    fontFamily = interFont
                                )
                            }
                        )
                        FilterChip(
                            selected = sort == SortOption.AUTHOR,
                            onClick = { sort = SortOption.AUTHOR },
                            label = {
                                Text(
                                    stringResource(id = R.string.filter_sort_author),
                                    fontFamily = interFont
                                )
                            }
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                )
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            view.weakHapticFeedback()
                            onApply(emptySet(), null, SortOption.POPULARITY)
                            dismiss()
                        }) {
                            Text(
                                text = stringResource(id = R.string.filter_clear),
                                fontFamily = interFont,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Button(onClick = {
                            view.weakHapticFeedback()
                            onApply(selectedLanguages, genre, sort)
                            dismiss()
                        }) {
                            Text(
                                text = stringResource(id = R.string.filter_apply),
                                fontFamily = interFont,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Selected languages as chips; empty means “All”. “Add” opens a short menu of
 * the rest so a dozen catalog languages never fill the sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageChips(
    selected: Set<String>,
    options: List<BookLanguage>,
    addMenuOpen: Boolean,
    onAddMenuOpenChange: (Boolean) -> Unit,
    onChange: (Set<String>) -> Unit
) {
    val available = options.filter { it.isoCode !in selected }
    ChipRow {
        FilterChip(
            selected = selected.isEmpty(),
            onClick = { onChange(emptySet()) },
            label = {
                Text(stringResource(id = R.string.filter_option_all), fontFamily = interFont)
            }
        )
        selected.sorted().forEach { code ->
            FilterChip(
                selected = true,
                onClick = { onChange(selected - code) },
                label = {
                    Text(BookLanguage.endonym(code), fontFamily = interFont)
                }
            )
        }
        if (available.isNotEmpty()) {
            Box {
                FilterChip(
                    selected = false,
                    onClick = { onAddMenuOpenChange(true) },
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                stringResource(id = R.string.filter_add_language),
                                fontFamily = interFont
                            )
                        }
                    }
                )
                DropdownMenu(
                    expanded = addMenuOpen,
                    onDismissRequest = { onAddMenuOpenChange(false) }
                ) {
                    available.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    BookLanguage.endonym(option.isoCode),
                                    fontFamily = interFont
                                )
                            },
                            onClick = {
                                // Keep open so several languages can be added in one pass.
                                onChange(selected + option.isoCode)
                                if (available.size <= 1) onAddMenuOpenChange(false)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun FilterSectionHeader(titleRes: Int) {
    Text(
        text = stringResource(id = titleRes).uppercase(LocalLocale.current.platformLocale),
        fontFamily = interFont,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)
    )
}
