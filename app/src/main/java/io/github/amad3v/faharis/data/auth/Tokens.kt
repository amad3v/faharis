package io.github.amad3v.faharis.data.auth

import io.github.amad3v.faharis.data.remote.TokenResponseDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

@Serializable
data class Tokens(
  val accessToken: String,
  val refreshToken: String,
  /**
   * Epoch seconds.
   */
  val expiresAt: Long,
) {
  companion object {
    fun from(
      response: TokenResponseDto,
      nowEpochSeconds: Long,
    ): Tokens = Tokens(response.accessToken, response.refreshToken, nowEpochSeconds + response.expiresIn)
  }
}

/**
 * Where the signed-in user's tokens live. [current] is safe to call from OkHttp's threads.
 */
interface TokenStore {
  val tokens: StateFlow<Tokens?>

  fun current(): Tokens? = tokens.value

  fun save(tokens: Tokens)

  fun clear()
}

/**
 * For tests.
 */
class InMemoryTokenStore(
  initial: Tokens? = null,
) : TokenStore {
  private val state = MutableStateFlow(initial)
  override val tokens: StateFlow<Tokens?> = state.asStateFlow()

  override fun save(tokens: Tokens) {
    state.value = tokens
  }

  override fun clear() {
    state.value = null
  }
}
