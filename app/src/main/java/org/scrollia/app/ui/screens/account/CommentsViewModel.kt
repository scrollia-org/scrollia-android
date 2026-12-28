package org.scrollia.app.ui.screens.account

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.scrollia.app.R
import org.scrollia.app.account.AccountRepository
import org.scrollia.app.api.AccountRefused
import org.scrollia.app.api.models.Comment
import org.scrollia.app.api.models.CommentPage
import javax.inject.Inject

/** A line under the form; [name] fills the text when it speaks of a reader. */
data class CommentsMessage(@param:StringRes val text: Int, val name: String? = null)

data class CommentsState(
    /** The best voted, shown first. */
    val top: List<Comment> = emptyList(),
    /** The others, newest first; null until loaded. */
    val comments: List<Comment>? = null,
    val next: Long? = null,
    val busy: Boolean = false,
    val failed: Boolean = false,
    val message: CommentsMessage? = null,
)

@HiltViewModel
class CommentsViewModel @Inject constructor(
    private val accounts: AccountRepository
) : ViewModel() {

    var state by mutableStateOf(CommentsState())
        private set

    val key = accounts.key
    val account = accounts.account

    private var workId = 0
    private var following: Job? = null

    /** Loads the comments of a work, again whenever the reader signs in or out. */
    fun show(workId: Int) {
        this.workId = workId
        if (following != null) return
        following = viewModelScope.launch { accounts.key.collect { load() } }
    }

    fun load() = run {
        try {
            if (accounts.key.value != null && accounts.account.value == null) accounts.load()
            state = state.with(accounts.api.comments(workId, accounts.key.value))
        } catch (exc: Exception) {
            if (state.comments == null) state = state.copy(failed = true)
            throw exc
        }
        null
    }

    fun more() = run {
        val page = accounts.api.comments(workId, accounts.key.value, before = state.next)
        state = state.copy(comments = state.comments.orEmpty() + page.comments, next = page.next)
        null
    }

    /** Publishes [text]. [onPublished] clears the field, only once it is safe on the server. */
    fun publish(text: String, onPublished: () -> Unit) = run {
        if (accounts.account.value?.rules != true) {
            // The box beside the button was ticked: the form does not send without it.
            accounts.update { accounts.api.acceptRules(it) }
        }
        state = state.with(accounts.signedIn { accounts.api.comment(workId, it, text) })
        onPublished()
        null
    }

    /** Votes, or withdraws the vote when [value] is the current one. The order stays put. */
    fun vote(comment: Comment, value: Int) = run {
        val vote = accounts.signedIn {
            accounts.api.vote(it, comment.id, if (comment.myVote == value) 0 else value)
        }
        if (vote.hidden) {
            remove { it.id == comment.id }
            CommentsMessage(R.string.comments_hidden)
        } else {
            change(comment.id) { it.copy(score = vote.score, myVote = vote.myVote) }
            null
        }
    }

    fun delete(comment: Comment) = run {
        accounts.signedIn { accounts.api.deleteComment(it, comment.id) }
        remove { it.id == comment.id }
        null
    }

    fun report(comment: Comment) = run {
        accounts.api.reportComment(comment.id)
        CommentsMessage(R.string.comments_reported)
    }

    fun reportReader(comment: Comment) = run {
        accounts.api.reportReader(comment.id)
        CommentsMessage(R.string.comments_reported)
    }

    fun block(comment: Comment) = run {
        accounts.signedIn { accounts.api.blockReader(it, comment.id) }
        remove { it.name == comment.name }
        CommentsMessage(R.string.comments_blocked_done, comment.name)
    }

    private fun CommentsState.with(page: CommentPage) =
        copy(top = page.top, comments = page.comments, next = page.next, failed = false)

    private fun change(id: Long, edit: (Comment) -> Comment) {
        fun List<Comment>.edited() = map { if (it.id == id) edit(it) else it }
        state = state.copy(top = state.top.edited(), comments = state.comments?.edited())
    }

    private fun remove(gone: (Comment) -> Boolean) {
        state = state.copy(
            top = state.top.filterNot(gone), comments = state.comments?.filterNot(gone)
        )
    }

    private fun run(action: suspend () -> CommentsMessage?) {
        viewModelScope.launch {
            state = state.copy(busy = true, message = null)
            val message = try {
                action()
            } catch (exc: CancellationException) {
                throw exc
            } catch (exc: Exception) {
                CommentsMessage(
                    when {
                        state.failed -> R.string.comments_load_error
                        exc is AccountRefused && exc.status == 401 -> R.string.account_gone
                        exc is AccountRefused && exc.reason == "too-many-comments" ->
                            R.string.comments_too_many
                        else -> R.string.account_error
                    }
                )
            }
            state = state.copy(busy = false, message = message)
        }
    }
}
