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
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * A helper class to manage shared preferences
 *
 * @param context The context to use
 */
class PreferenceUtil(context: Context) {

    companion object {
        private const val PREFS_NAME = "scrollia_settings"

        // App theme preference keys
        const val APP_THEME_INT = "theme_settings"
        const val AMOLED_THEME_BOOL = "amoled_theme"

        // Reader preference keys
        const val READER_FONT_SIZE_INT = "reader_font_size"
        const val READER_FONT_STYLE_STR = "reader_font_style"
        const val READER_LINE_HEIGHT_FLOAT = "reader_line_height"
        const val READER_THEME_STR = "reader_theme"
        const val READER_JUSTIFY_BOOL = "reader_justify_text"
        const val READER_MODE_STR = "reader_mode"
        const val READER_KEEP_SCREEN_ON_BOOL = "reader_keep_screen_on"
        const val READER_PROGRESS_LINE_BOOL = "reader_progress_line"
        const val READER_CUSTOM_BRIGHTNESS_BOOL = "reader_custom_brightness"
        const val READER_BRIGHTNESS_FLOAT = "reader_brightness"
        const val READER_ORIENTATION_STR = "reader_orientation"

        // Home screen preference keys
        const val PREFERRED_BOOK_LANG_STR = "preferred_book_language"

        // Library screen preference keys
        const val LIBRARY_SORT_STR = "library_sort"

        // Temporary preference keys
        const val LIBRARY_ONBOARDING_BOOL = "show_library_onboarding"
        const val LIBRARY_SWIPE_TOOLTIP_BOOL = "show_library_tooltip"
    }

    // SharedPreferences instance
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Insert a string value into the preferences
     *
     * @param key The key to insert the value into
     * @param value The value to insert
     */
    fun putString(key: String, value: String) {
        prefs.edit { putString(key, value) }
    }

    /**
     * Insert an integer value into the preferences
     *
     * @param key The key to insert the value into
     * @param value The value to insert
     */
    fun putInt(key: String, value: Int) {
        prefs.edit { putInt(key, value) }
    }

    /**
     * Insert a boolean value into the preferences
     *
     * @param key The key to insert the value into
     * @param value The value to insert
     */
    fun putBoolean(key: String, value: Boolean) {
        prefs.edit { putBoolean(key, value) }
    }

    /**
     * Insert a float value into the preferences
     *
     * @param key The key to insert the value into
     * @param value The value to insert
     */
    fun putFloat(key: String, value: Float) {
        prefs.edit { putFloat(key, value) }
    }

    /**
     * Get a string value from the preferences
     *
     * @param key The key to get the value from
     * @param defValue The default value to return if the key does not exist
     */
    fun getString(key: String, defValue: String): String? {
        return prefs.getString(key, defValue)
    }

    /**
     * Get an integer value from the preferences
     *
     * @param key The key to get the value from
     * @param defValue The default value to return if the key does not exist
     */
    fun getInt(key: String, defValue: Int): Int {
        return prefs.getInt(key, defValue)
    }

    /**
     * Get a boolean value from the preferences
     *
     * @param key The key to get the value from
     * @param defValue The default value to return if the key does not exist
     */
    fun getBoolean(key: String, defValue: Boolean): Boolean {
        return prefs.getBoolean(key, defValue)
    }

    /**
     * Get a float value from the preferences
     *
     * @param key The key to get the value from
     * @param defValue The default value to return if the key does not exist
     */
    fun getFloat(key: String, defValue: Float): Float {
        return prefs.getFloat(key, defValue)
    }
}