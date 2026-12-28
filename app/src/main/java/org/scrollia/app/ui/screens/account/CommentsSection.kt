package org.scrollia.app.ui.screens.account

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.scrollia.app.R
import org.scrollia.app.api.models.Account
import org.scrollia.app.api.models.Comment
import org.scrollia.app.ui.theme.frauncesFont
import org.scrollia.app.ui.theme.interFont
import org.scrollia.app.ui.theme.literataFont

private const val COMMENT_LENGTH = 1000

/** Public comments of a work, after its synopsis: the book goes first. */
@Composable
fun CommentsSection(workId: Int, onAccount: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: CommentsViewModel = hiltViewModel()
    LaunchedEffect(workId) { viewModel.show(workId) }
    val state = viewModel.state
    val key by viewModel.key.collectAsState()
    val account by viewModel.account.collectAsState()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = stringResource(id = R.string.comments_title),
            modifier = Modifier.semantics { heading() },
            fontSize = 18.sp,
            fontFamily = frauncesFont,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground
        )

        val waitUntil = account?.speaksFrom
        when {
            key == null -> QuietButton(R.string.comments_sign_in, onClick = onAccount)
            waitUntil != null -> HelpText(
                stringResource(id = R.string.comments_wait, mediumDateTime(waitUntil))
            )
            else -> account?.let { CommentForm(it, viewModel, onAccount) }
        }

        state.message?.let {
            Text(
                text = if (it.name == null) stringResource(id = it.text)
                else stringResource(id = it.text, it.name),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                fontFamily = interFont,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (state.failed && !state.busy) {
            QuietButton(R.string.network_error_retry) { viewModel.load() }
        }

        val others = state.comments
        if (others != null) {
            if (others.isEmpty() && state.top.isEmpty()) {
                HelpText(stringResource(id = R.string.comments_none))
            }
            val all = state.top.map { it to true } + others.map { it to false }
            Column {
                all.forEachIndexed { index, (comment, top) ->
                    CommentRow(
                        comment = comment,
                        top = top,
                        canVote = key != null && account != null && waitUntil == null &&
                            !comment.mine && !state.busy,
                        signedIn = key != null,
                        viewModel = viewModel
                    )
                    if (index < all.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            if (state.next != null) {
                QuietButton(R.string.comments_more, enabled = !state.busy) { viewModel.more() }
            }
        }
    }
}

@Composable
private fun CommentForm(account: Account, viewModel: CommentsViewModel, onAccount: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var accepted by rememberSaveable { mutableStateOf(false) }
    val busy = viewModel.state.busy

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Signature(account.name, account.avatar, Modifier.weight(1f))
            QuietButton(R.string.comments_change, onClick = onAccount)
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(COMMENT_LENGTH) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(id = R.string.comments_yours), fontFamily = interFont) },
            textStyle = MaterialTheme.typography.bodyLarge,
            minLines = 3,
            shape = RoundedCornerShape(8.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        )
        HelpText(stringResource(id = R.string.comments_help))
        // Asked once, before the first comment; the API keeps it and enforces it.
        if (!account.rules) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(accepted, role = Role.Checkbox) { accepted = it },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Checkbox(checked = accepted, onCheckedChange = null)
                HelpText(stringResource(id = R.string.comments_accept))
            }
        }
        PrimaryButton(
            R.string.comments_publish,
            enabled = !busy && text.isNotBlank() && (account.rules || accepted)
        ) { viewModel.publish(text) { text = "" } }
    }
}

/** What can be asked to confirm about a comment. */
private enum class CommentAction(val label: Int, val question: Int) {
    Delete(R.string.comments_delete, R.string.comments_delete_ask),
    Report(R.string.comments_report, R.string.comments_report_ask),
    ReportReader(R.string.comments_report_reader, R.string.comments_report_reader_ask),
    Block(R.string.comments_block, R.string.comments_block_ask)
}

@Composable
private fun CommentRow(
    comment: Comment,
    top: Boolean,
    canVote: Boolean,
    signedIn: Boolean,
    viewModel: CommentsViewModel
) {
    var asking by remember { mutableStateOf<CommentAction?>(null) }
    Row(
        modifier = Modifier
            .padding(vertical = 16.dp)
            .height(IntrinsicSize.Min)
    ) {
        if (top) {
            VerticalDivider(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 14.dp),
                thickness = 2.dp,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Signature(comment.name, comment.avatar)
            val date = mediumDate(comment.createdAt)
            Text(
                text = if (top) "${stringResource(id = R.string.comments_top)} · $date" else date,
                fontFamily = interFont,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = literataFont, textDirection = TextDirection.Content
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoteButton(
                    R.drawable.ic_vote_up, stringResource(id = R.string.comments_vote_up),
                    pressed = comment.myVote == 1, enabled = canVote
                ) { viewModel.vote(comment, 1) }
                val score = scoreText(comment.score)
                Text(
                    text = signed(comment.score),
                    modifier = Modifier
                        .widthIn(min = 24.dp)
                        .semantics { this.contentDescription = score },
                    textAlign = TextAlign.Center,
                    fontFamily = interFont,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                VoteButton(
                    R.drawable.ic_vote_down, stringResource(id = R.string.comments_vote_down),
                    pressed = comment.myVote == -1, enabled = canVote
                ) { viewModel.vote(comment, -1) }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    CommentMenu(
                        actions = when {
                            comment.mine -> listOf(CommentAction.Delete)
                            signedIn -> CommentAction.entries - CommentAction.Delete
                            // Blocking belongs to an account; reporting does not.
                            else -> listOf(CommentAction.Report, CommentAction.ReportReader)
                        }
                    ) { asking = it }
                }
            }
        }
    }
    asking?.let { action ->
        ConfirmDialog(
            title = stringResource(id = action.question, comment.name),
            text = null,
            confirm = stringResource(id = action.label),
            onDismiss = { asking = null }
        ) {
            when (action) {
                CommentAction.Delete -> viewModel.delete(comment)
                CommentAction.Report -> viewModel.report(comment)
                CommentAction.ReportReader -> viewModel.reportReader(comment)
                CommentAction.Block -> viewModel.block(comment)
            }
        }
    }
}

@Composable
private fun VoteButton(
    @DrawableRes icon: Int, label: String, pressed: Boolean, enabled: Boolean, onClick: () -> Unit
) {
    IconToggleButton(
        checked = pressed,
        onCheckedChange = { onClick() },
        enabled = enabled,
        colors = IconButtonDefaults.iconToggleButtonColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            checkedContentColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Icon(ImageVector.vectorResource(id = icon), contentDescription = label)
    }
}

@Composable
private fun CommentMenu(actions: List<CommentAction>, onPick: (CommentAction) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(
            Icons.Filled.MoreVert,
            contentDescription = stringResource(id = R.string.comments_options),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        actions.forEach { action ->
            DropdownMenuItem(
                text = { Text(stringResource(id = action.label), fontFamily = interFont) },
                onClick = { open = false; onPick(action) }
            )
        }
    }
}
