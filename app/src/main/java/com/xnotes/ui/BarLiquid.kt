package com.xnotes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * ryz: the bar's liquid settings, on a button in the bar itself, the way the prototype has it.
 * Liquid on or off, how strong the glass is, and the bar's own colour, without leaving the note.
 */
@Composable
internal fun BarLiquidButton() {
    val home = LocalHomePrefs.current ?: return
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { open = !open },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "\u2699",
                color = if (open) Color(0xFF3AA0FF) else Color(0xFF8A8A8E),
                fontSize = 17.sp,
            )
        }
        if (open) {
            ToolMenu(title = "Bar liquid \u00b7 ryz", onDismiss = { open = false }) {
                MenuSwitch("Liquid glass", home.prefs.liquidGlass) { on ->
                    home.update(home.prefs.copy(liquidGlass = on))
                }
                MenuSlider(
                    "Strength",
                    home.prefs.glassIntensity.toFloat(),
                    0f..100f,
                    1f,
                    child = true,
                ) { v ->
                    home.update(home.prefs.copy(glassIntensity = v.toInt()))
                }
                BarColourField()
            }
        }
    }
}
