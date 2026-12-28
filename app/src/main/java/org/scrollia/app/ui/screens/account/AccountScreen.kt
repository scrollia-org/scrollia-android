package org.scrollia.app.ui.screens.account

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.scrollia.app.R
import org.scrollia.app.account.AccountRepository
import org.scrollia.app.api.models.Account
import org.scrollia.app.api.models.AccountBook
import org.scrollia.app.api.models.OwnComment
import org.scrollia.app.ui.common.CustomTopAppBar
import org.scrollia.app.ui.common.ProgressLabel
import org.scrollia.app.ui.navigation.Screens
import org.scrollia.app.ui.theme.frauncesFont
import org.scrollia.app.ui.theme.interFont
import org.scrollia.app.ui.theme.literataFont
import java.io.IOException

/** One rhythm for the page, as on the web: xl between sections, lg inside, md between items. */
private val SectionGap = 40.dp
private val GroupGap = 20.dp
private val ItemGap = 12.dp

@Composable
fun AccountScreen(navController: NavController) {
    val viewModel: AccountViewModel = hiltViewModel()
    val key by viewModel.key.collectAsState()

    Scaffold(
        topBar = {
            CustomTopAppBar(
                headerText = stringResource(id = R.string.account_setting),
                onBackButtonClicked = { navController.navigateUp() }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(top = paddingValues.calculateTopPadding())
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(SectionGap)
            ) {
                when (val current = key) {
                    null -> SignedOut(viewModel)
                    else -> SignedIn(viewModel, current, navController)
                }
            }
        }
    }
}

@Composable
private fun SignedOut(viewModel: AccountViewModel) {
    val state = viewModel.state
    var typed by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
        state.message?.let { Message(it) }
        Text(
            text = stringResource(id = R.string.account_intro),
            fontFamily = literataFont,
            fontSize = 16.sp,
            lineHeight = 26.sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        PrimaryButton(R.string.account_create, enabled = !state.busy) { viewModel.create() }
        HelpText(stringResource(id = R.string.account_terms))
    }
    Section(R.string.account_have_key) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it.take(40) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(id = R.string.account_key), fontFamily = interFont) },
            placeholder = { Text("XXXX-XXXX-XXXX-XXXX", fontFamily = interFont) },
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
            // Password: keyboards neither learn nor suggest it. It stays readable to check it.
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password
            )
        )
        SecondaryButton(
            R.string.account_sign_in, enabled = !state.busy && typed.isNotBlank()
        ) { viewModel.signIn(typed) }
    }
}

@Composable
private fun SignedIn(viewModel: AccountViewModel, key: String, navController: NavController) {
    val state = viewModel.state
    val account by viewModel.account.collectAsState()
    val elsewhere by viewModel.elsewhere.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
        account?.let { Identity(it, enabled = !state.busy, onRoll = viewModel::rollName) }
        state.message?.let { Message(it) }
        if (account == null && !state.busy) {
            SecondaryButton(R.string.network_error_retry) { viewModel.load() }
        }
        KeyBox(key, shown = state.keyShown, onToggle = viewModel::toggleKey)
    }

    Section(R.string.account_other_devices) {
        if (elsewhere.isEmpty()) HelpText(stringResource(id = R.string.account_other_empty))
        elsewhere.forEach { book ->
            BookRow(book) {
                navController.navigate(Screens.BookDetailScreen.withBookId("${book.edition}", book.language))
            }
        }
    }

    state.comments?.let { comments ->
        Section(R.string.account_comments) {
            if (comments.isEmpty()) HelpText(stringResource(id = R.string.account_no_comments))
            comments.forEach { comment ->
                OwnCommentRow(comment) {
                    navController.navigate(Screens.BookDetailScreen.withBookId("${comment.work}"))
                }
            }
        }
    }

    if (state.blocked.isNotEmpty()) {
        Section(R.string.account_blocked) {
            state.blocked.forEach { reader ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Signature(reader.name, reader.avatar, Modifier.weight(1f))
                    QuietButton(R.string.account_unblock, enabled = !state.busy) {
                        viewModel.unblock(reader)
                    }
                }
            }
        }
    }

    account?.let { current ->
        Section(R.string.account_avatar) {
            AvatarPicker(current.avatar, enabled = !state.busy, onPick = viewModel::setAvatar)
        }
    }

    Section(R.string.account_data) { SessionAndData(viewModel) }
}

@Composable
private fun Identity(account: Account, enabled: Boolean, onRoll: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Signature(account.name, account.avatar, size = 20.sp)
        // The name can change until the account may comment; from then on it is fixed.
        if (account.speaksFrom != null) {
            TextButton(onClick = onRoll, enabled = enabled) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = R.drawable.ic_dice),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(id = R.string.account_roll),
                    modifier = Modifier.padding(start = 8.dp),
                    fontFamily = interFont
                )
            }
        }
    }
}

/** Folded most of the time: whoever sees the key can enter the account. */
@Composable
private fun KeyBox(key: String, shown: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val readable = AccountRepository.readableKey(key)
    var copied by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(ItemGap)) {
        SecondaryButton(R.string.account_key, onClick = onToggle)
        if (shown) {
            SelectionContainer {
                Text(
                    text = readable,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            QuietButton(if (copied) R.string.account_copied else R.string.account_copy) {
                copyKey(context, readable)
                copied = true
            }
            HelpText(stringResource(id = R.string.account_key_help))
        }
    }
}

/** Marked as sensitive, so the system does not show it in its clipboard preview. */
private fun copyKey(context: Context, key: String) {
    val clip = ClipData.newPlainText("Scrollia", key)
    clip.description.extras = PersistableBundle().apply {
        putBoolean(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                "android.content.extra.IS_SENSITIVE"
            }, true
        )
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

@Composable
private fun BookRow(book: AccountBook, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ItemTitle(book.title)
        Text(
            text = book.author,
            fontFamily = interFont,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val percent = if (book.fraction >= AccountRepository.FINISHED) 100
        else (book.fraction * 100).toInt()
        ProgressLabel(stringResource(id = R.string.account_percent, percent))
    }
}

@Composable
private fun OwnCommentRow(comment: OwnComment, onClick: () -> Unit) {
    val language = LocalLocale.current.platformLocale.language
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ItemTitle(comment.titles[language] ?: comment.title)
        Text(
            text = comment.text,
            fontFamily = literataFont,
            fontSize = 15.sp,
            lineHeight = 23.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onBackground
        )
        val details = listOfNotNull(
            mediumDate(comment.createdAt),
            scoreText(comment.score),
            stringResource(id = R.string.account_comment_hidden).takeIf { comment.hidden }
        )
        ProgressLabel(details.joinToString(" · "))
    }
}

@Composable
private fun ItemTitle(text: String) {
    Text(
        text = text,
        fontFamily = frauncesFont,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
private fun AvatarPicker(selected: String, enabled: Boolean, onPick: (Avatar) -> Unit) {
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(ItemGap)
    ) {
        Avatar.entries.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(ItemGap)) {
                row.forEach { avatar ->
                    val chosen = avatar.id == selected
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(shape)
                            .border(
                                width = if (chosen) 2.dp else 1.dp,
                                color = if (chosen) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = shape
                            )
                            .selectable(
                                selected = chosen, enabled = enabled, role = Role.RadioButton
                            ) { if (!chosen) onPick(avatar) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = avatar.icon),
                            contentDescription = stringResource(id = avatar.label),
                            tint = if (chosen) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionAndData(viewModel: AccountViewModel) {
    val context = LocalContext.current
    val busy = viewModel.state.busy
    var asking by remember { mutableStateOf<Confirmation?>(null) }
    val saveTo = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.export { data ->
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(data.toByteArray()) }
                    ?: throw IOException("No output")
            }
        }
    }

    SecondaryButton(R.string.account_export, enabled = !busy) { saveTo.launch("scrollia.json") }
    SecondaryButton(R.string.account_sign_out, enabled = !busy) { asking = Confirmation.SignOut }
    SecondaryButton(R.string.account_delete, enabled = !busy, danger = true) {
        asking = Confirmation.Delete
    }

    asking?.let { question ->
        ConfirmDialog(
            title = stringResource(id = question.title),
            text = stringResource(id = question.help),
            confirm = stringResource(id = question.confirm),
            onDismiss = { asking = null }
        ) {
            when (question) {
                Confirmation.SignOut -> viewModel.signOut()
                Confirmation.Delete -> viewModel.delete()
            }
        }
    }
}

private enum class Confirmation(
    @param:StringRes val title: Int, @param:StringRes val help: Int, @param:StringRes val confirm: Int
) {
    SignOut(R.string.account_sign_out, R.string.account_sign_out_help, R.string.account_sign_out),
    Delete(R.string.account_delete, R.string.account_delete_help, R.string.account_delete_forever)
}

@Composable
fun ConfirmDialog(
    title: String, text: String?, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = MaterialTheme.colorScheme.onSurface) },
        text = text?.let { { HelpText(it) } },
        confirmButton = {
            Button(onClick = { onDismiss(); onConfirm() }) { Text(confirm, fontFamily = interFont) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.cancel), fontFamily = interFont)
            }
        }
    )
}

@Composable
private fun Section(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ItemGap)) {
        Text(
            text = stringResource(id = title),
            modifier = Modifier
                .padding(bottom = 4.dp)
                .semantics { heading() },
            fontFamily = frauncesFont,
            fontWeight = FontWeight.Medium,
            fontSize = 22.sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        content()
    }
}

@Composable
fun Message(@StringRes text: Int) {
    Text(
        text = stringResource(id = text),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        fontFamily = interFont,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.primary
    )
}

private val ButtonShape = RoundedCornerShape(8.dp)
private val ButtonPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)

@Composable
fun PrimaryButton(@StringRes text: Int, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, enabled = enabled, shape = ButtonShape, contentPadding = ButtonPadding) {
        Text(stringResource(id = text), fontFamily = interFont, fontSize = 15.sp)
    }
}

@Composable
private fun SecondaryButton(
    @StringRes text: Int, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit
) {
    OutlinedButton(
        onClick, enabled = enabled, shape = ButtonShape, contentPadding = ButtonPadding,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            stringResource(id = text), fontFamily = interFont, fontSize = 15.sp,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                danger -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onBackground
            }
        )
    }
}

@Composable
fun QuietButton(@StringRes text: Int, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick, enabled = enabled, contentPadding = PaddingValues(0.dp)) {
        Text(stringResource(id = text), fontFamily = interFont, fontSize = 14.sp)
    }
}
