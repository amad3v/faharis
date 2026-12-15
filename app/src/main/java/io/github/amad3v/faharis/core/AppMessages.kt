package io.github.amad3v.faharis.core

import io.github.amad3v.faharis.data.auth.OAuthException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A snackbar: its text and, optionally, one action ("Undo") run if the user taps it.
 */
data class Message(
  val text: String,
  val actionLabel: String? = null,
  val onAction: (() -> Unit)? = null,
)

/**
 * One app-wide snackbar queue, so any screen or the login redirect can report something. A new message replaces the
 * one on screen instead of waiting for it, so a run of "+1 · Undo" snackbars keeps up with the taps.
 */
@Singleton
class AppMessages
  @Inject
  constructor() {
    private val flow = MutableSharedFlow<Message>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val messages: SharedFlow<Message> = flow

    fun show(message: String) {
      flow.tryEmit(Message(message))
    }

    /**
     * A message with an action button; [onAction] runs on the main thread when the button is tapped.
     */
    fun show(
      message: String,
      actionLabel: String,
      onAction: () -> Unit,
    ) {
      flow.tryEmit(Message(message, actionLabel, onAction))
    }

    fun error(
      prefix: String,
      e: Throwable,
    ) = show("$prefix: ${describe(e)}")
  }

fun describe(e: Throwable): String =
  when (e) {
    is HttpException ->
      when (e.code()) {
        401 -> "please sign in again"
        403 -> "MAL refused the request (rate limit?)"
        404 -> "not found"
        429 -> "too many requests, wait a moment"
        in 500..599 -> "MAL is having trouble (HTTP ${e.code()})"
        else -> "HTTP ${e.code()}"
      }
    // Before IOException, which it extends: MAL answered, the network is fine.
    is OAuthException -> if (e.code in 400..401) "MAL rejected the login, try again" else "MAL login error (HTTP ${e.code})"
    is IOException -> "no connection"
    else -> e.message ?: e::class.simpleName.orEmpty()
  }
