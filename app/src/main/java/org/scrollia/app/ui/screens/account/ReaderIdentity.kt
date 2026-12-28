package org.scrollia.app.ui.screens.account

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.scrollia.app.R
import org.scrollia.app.ui.theme.interFont
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The icons a reader can choose; the ids are those of the API. */
enum class Avatar(val id: String, @param:DrawableRes val icon: Int, @param:StringRes val label: Int) {
    Cat("cat", R.drawable.ic_avatar_cat, R.string.avatar_cat),
    Dog("dog", R.drawable.ic_avatar_dog, R.string.avatar_dog),
    Panda("panda", R.drawable.ic_avatar_panda, R.string.avatar_panda),
    Rabbit("rabbit", R.drawable.ic_avatar_rabbit, R.string.avatar_rabbit),
    Squirrel("squirrel", R.drawable.ic_avatar_squirrel, R.string.avatar_squirrel),
    Turtle("turtle", R.drawable.ic_avatar_turtle, R.string.avatar_turtle),
    Snail("snail", R.drawable.ic_avatar_snail, R.string.avatar_snail),
    Bird("bird", R.drawable.ic_avatar_bird, R.string.avatar_bird),
    Fish("fish", R.drawable.ic_avatar_fish, R.string.avatar_fish),
    Bug("bug", R.drawable.ic_avatar_bug, R.string.avatar_bug),
    Ghost("ghost", R.drawable.ic_avatar_ghost, R.string.avatar_ghost),
    Robot("robot", R.drawable.ic_avatar_robot, R.string.avatar_robot),
    Crown("crown", R.drawable.ic_avatar_crown, R.string.avatar_crown),
    Coffee("coffee", R.drawable.ic_avatar_coffee, R.string.avatar_coffee),
    Croissant("croissant", R.drawable.ic_avatar_croissant, R.string.avatar_croissant),
    Rocket("rocket", R.drawable.ic_avatar_rocket, R.string.avatar_rocket);

    companion object {
        fun of(id: String): Avatar? = entries.firstOrNull { it.id == id }
    }
}

/** Icon and public name of a reader. */
@Composable
fun Signature(name: String, avatar: String, modifier: Modifier = Modifier, size: TextUnit = 14.sp) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Avatar.of(avatar)?.let {
            Icon(
                imageVector = ImageVector.vectorResource(id = it.icon),
                contentDescription = null, // The name follows
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(if (size > 16.sp) 28.dp else 20.dp)
            )
        }
        Text(
            text = name,
            fontFamily = interFont,
            fontWeight = FontWeight.Medium,
            fontSize = size,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

/** Quiet explanatory text in the voice of the interface; links open in the browser. */
@Composable
fun HelpText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = AnnotatedString.fromHtml(
            htmlString = text,
            linkStyles = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary))
        ),
        modifier = modifier,
        fontFamily = interFont,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** "Score: 3", with a true minus sign. */
@Composable
fun scoreText(score: Int): String =
    stringResource(id = R.string.comments_score, signed(score))

fun signed(score: Int): String = if (score < 0) "\u2212${-score}" else score.toString()

fun mediumDate(iso: String): String = format(iso, DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

fun mediumDateTime(iso: String): String =
    format(iso, DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))

private fun format(iso: String, formatter: DateTimeFormatter): String = runCatching {
    formatter.withZone(ZoneId.systemDefault()).format(Instant.parse(iso))
}.getOrDefault("")
