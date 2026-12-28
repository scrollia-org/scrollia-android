package org.scrollia.app.api.models

import androidx.annotation.Keep
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** An optional reader account, as its owner sees it. */
@Keep
@Serializable
data class Account(
    val name: String,
    val avatar: String,
    /** When a new account may start to comment and vote (ISO instant); null once it may. */
    @SerialName("speaks_from") val speaksFrom: String? = null,
    /** Whether the reader accepted the community rules. */
    val rules: Boolean = false,
)

@Keep
@Serializable
data class AccountKey(val key: String)

/** A reading position kept in the account. [fraction] is of the text of the book, 0..1. */
@Keep
@Serializable
data class AccountBook(
    val edition: Int,
    val fraction: Float,
    /** When it was read, in milliseconds. */
    val at: Long,
    val title: String = "",
    val author: String = "",
    val language: String = "",
)

@Keep
@Serializable
data class AccountBooks(val books: List<AccountBook>)

@Keep
@Serializable
data class Comment(
    val id: Long,
    val name: String,
    val avatar: String,
    val text: String,
    @SerialName("created_at") val createdAt: String,
    val mine: Boolean = false,
    val score: Int = 0,
    @SerialName("my_vote") val myVote: Int = 0,
)

@Keep
@Serializable
data class CommentPage(
    val count: Int = 0,
    /** The best voted, only on the first page. */
    val top: List<Comment> = emptyList(),
    val comments: List<Comment> = emptyList(),
    /** Continues the list through `before`; null at the end. */
    val next: Long? = null,
)

@Keep
@Serializable
data class CommentVote(
    val score: Int,
    @SerialName("my_vote") val myVote: Int,
    val hidden: Boolean = false,
)

/** One of the reader's own comments, with the work it belongs to. */
@Keep
@Serializable
data class OwnComment(
    val id: Long,
    val work: Int,
    val text: String,
    @SerialName("created_at") val createdAt: String,
    val hidden: Boolean = false,
    val score: Int = 0,
    val title: String = "",
    val titles: Map<String, String> = emptyMap(),
)

@Keep
@Serializable
data class OwnComments(val comments: List<OwnComment>)

@Keep
@Serializable
data class BlockedReader(val name: String, val avatar: String)

@Keep
@Serializable
data class BlockedReaders(val blocked: List<BlockedReader>)
