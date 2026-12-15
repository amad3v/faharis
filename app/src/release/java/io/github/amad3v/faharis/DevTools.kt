package io.github.amad3v.faharis

import android.content.Context
import io.github.amad3v.faharis.data.auth.TokenStore

/**
 * Release builds: no developer hooks (see the debug source set).
 */
object DevTools {
  @Suppress("UNUSED_PARAMETER")
  fun importTokens(
    context: Context,
    store: TokenStore,
  ) = Unit
}
