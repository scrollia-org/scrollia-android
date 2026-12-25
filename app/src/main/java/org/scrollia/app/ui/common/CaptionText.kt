package org.scrollia.app.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.scrollia.app.ui.theme.interFont

/**
 * Editorial "seal" for section headers: Inter 500, 12 sp, uppercase, wide tracking (§3).
 * Never gold (tertiary) text: it fails contrast on paper.
 */
@Composable
fun CaptionText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text.uppercase(LocalConfiguration.current.locales[0]),
        fontFamily = interFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 1.2.sp,
        color = color,
        modifier = modifier
    )
}
