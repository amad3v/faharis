package io.github.amad3v.faharis

import android.content.Context
import android.util.Log
import io.github.amad3v.faharis.data.auth.TokenStore
import io.github.amad3v.faharis.data.auth.Tokens
import io.github.amad3v.faharis.data.remote.MalJson
import io.github.amad3v.faharis.data.remote.TokenResponseDto
import java.io.File

/**
 * Debug builds only (the release source set has a no-op): signs in without typing a MAL password.
 * Drop a token response (the JSON MAL's token endpoint returns) at files/debug_tokens.json with
 * `adb shell run-as io.github.amad3v.faharis sh -c 'cat > files/debug_tokens.json' < tokens.json`
 * and start the app; the file is deleted once read.
 */
object DevTools {
  fun importTokens(
    context: Context,
    store: TokenStore,
  ) {
    val file = File(context.filesDir, "debug_tokens.json")
    if (!file.exists()) return
    try {
      val response = MalJson.decodeFromString(TokenResponseDto.serializer(), file.readText())
      store.save(Tokens.from(response, System.currentTimeMillis() / 1000))
      Log.i("DevTools", "imported debug tokens")
    } catch (e: Exception) {
      Log.w("DevTools", "debug_tokens.json unreadable", e)
    } finally {
      file.delete()
    }
  }
}
