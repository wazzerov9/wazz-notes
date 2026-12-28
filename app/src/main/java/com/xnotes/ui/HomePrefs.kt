package com.xnotes.ui

import androidx.compose.runtime.compositionLocalOf
import com.xnotes.settings.Preferences

/**
 * ryz: the settings, handed to anything drawn inside the editor. The editor itself owns the file,
 * so a bar button reads and writes through here instead of reaching for the host.
 */
internal class HomePrefs(
    val prefs: Preferences,
    val update: (Preferences) -> Unit,
)

internal val LocalHomePrefs = compositionLocalOf<HomePrefs?> { null }
