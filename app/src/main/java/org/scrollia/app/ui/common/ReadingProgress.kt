package org.scrollia.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.scrollia.app.R
import org.scrollia.app.database.progress.ProgressData
import org.scrollia.app.ui.theme.interFont

/**
 * Reading progress as the Library and the book detail show it: a thin line with a
 * percentage ([percentRes] words it), or a Finished marker.
 */
@Composable
fun ReadingProgress(
    progress: ProgressData,
    modifier: Modifier = Modifier,
    @StringRes percentRes: Int = R.string.progress_percent
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (progress.finished) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            ProgressLabel(text = stringResource(id = R.string.library_finished))
        } else {
            ProgressLine(progress = progress.progress, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            ProgressLabel(text = stringResource(id = percentRes, progress.progressPercent()))
        }
    }
}

/** Discreet line for a book's [progress] in 0..1. */
@Composable
fun ProgressLine(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.height(2.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
        strokeCap = StrokeCap.Butt,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}

@Composable
fun ProgressLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontFamily = interFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}
