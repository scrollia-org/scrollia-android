package org.scrollia.app.ui.screens.account

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.scrollia.app.R
import org.scrollia.app.account.AccountRepository
import org.scrollia.app.api.AccountRefused
import org.scrollia.app.api.models.BlockedReader
import org.scrollia.app.api.models.OwnComment
import org.scrollia.app.database.library.LibraryDao
import javax.inject.Inject

data class AccountScreenState(
    /** An action is running: its buttons wait. */
    val busy: Boolean = false,
    @param:StringRes val message: Int? = null,
    val keyShown: Boolean = false,
    /** The reader's own comments; null until loaded. */
    val comments: List<OwnComment>? = null,
    val blocked: List<BlockedReader> = emptyList(),
)

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val accounts: AccountRepository,
    libraryDao: LibraryDao,
) : ViewModel() {

    var state by mutableStateOf(AccountScreenState())
        private set

    val key = accounts.key
    val account = accounts.account

    /** Books of the account that are not on this device; the others are in the library. */
    val elsewhere = combine(accounts.books, libraryDao.getAllItemsAsFlow().map { items ->
        items.map { it.bookId }.toSet()
    }) { books, here -> books.filter { it.edition !in here } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            accounts.key.filterNotNull().collect {
                state = state.copy(comments = null, blocked = emptyList()) // Of another account
                load()
            }
        }
    }

    /** Loads the account and what it holds. Also the retry after a failure. */
    fun load() = run {
        accounts.load()
        val comments = accounts.signedIn { accounts.api.ownComments(it) }
        val blocked = accounts.signedIn { accounts.api.blocked(it) }
        state = state.copy(comments = comments, blocked = blocked)
        accounts.syncSoon()
        state.message
    }

    fun create() = run {
        accounts.create()
        state = state.copy(keyShown = true)
        R.string.account_created
    }

    fun signIn(typed: String) = run(keyError = R.string.account_error_key) {
        accounts.signIn(typed)
        null
    }

    fun toggleKey() {
        state = state.copy(keyShown = !state.keyShown)
    }

    fun rollName() = run {
        accounts.update { accounts.api.rollName(it) }
        R.string.account_rolled
    }

    fun setAvatar(avatar: Avatar) = run {
        accounts.update { accounts.api.setAvatar(it, avatar.id) }
        null
    }

    fun unblock(reader: BlockedReader) = run {
        state = state.copy(blocked = accounts.signedIn { accounts.api.unblock(it, reader.name) })
        null
    }

    fun export(write: suspend (String) -> Unit) = run {
        write(accounts.signedIn { accounts.api.export(it) })
        R.string.account_exported
    }

    fun signOut() {
        accounts.signOut()
        state = AccountScreenState(message = R.string.account_signed_out)
    }

    fun delete() = run {
        accounts.delete()
        state = AccountScreenState(busy = true)
        R.string.account_deleted
    }

    /** Runs an action and says how it went. */
    private fun run(keyError: Int = R.string.account_gone, action: suspend () -> Int?) {
        viewModelScope.launch {
            state = state.copy(busy = true)
            val message = try {
                action()
            } catch (exc: CancellationException) {
                throw exc
            } catch (exc: Exception) {
                when {
                    exc is AccountRefused && exc.status == 401 -> keyError
                    exc is AccountRefused && exc.status == 429 -> R.string.account_error_too_many
                    else -> R.string.account_error
                }
            }
            state = state.copy(busy = false, message = message)
        }
    }
}
