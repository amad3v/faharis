package io.github.amad3v.faharis.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.amad3v.faharis.data.remote.MalJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tokens as AES-256-GCM ciphertext in a private file; the key never leaves the Android Keystore. File layout:
 * 12-byte IV, then the ciphertext of the JSON-encoded [Tokens].
 */
@Singleton
class KeystoreTokenStore
  @Inject
  constructor(
    @ApplicationContext context: Context,
  ) : TokenStore {
    private val file = AtomicFile(File(context.noBackupFilesDir, "mal_tokens.bin"))
    private val state = MutableStateFlow(load())
    override val tokens: StateFlow<Tokens?> = state.asStateFlow()

    @Synchronized
    override fun save(tokens: Tokens) {
      val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
      val sealed = cipher.iv + cipher.doFinal(MalJson.encodeToString(Tokens.serializer(), tokens).toByteArray())
      val out = file.startWrite()
      try {
        out.write(sealed)
        file.finishWrite(out)
      } catch (e: Exception) {
        file.failWrite(out)
        throw e
      }
      state.value = tokens
    }

    @Synchronized
    override fun clear() {
      file.delete()
      state.value = null
    }

    private fun load(): Tokens? =
      try {
        if (!file.baseFile.exists()) {
          null
        } else {
          val bytes = file.readFully()
          val cipher = Cipher.getInstance(TRANSFORMATION)
          cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
          val json = cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE).decodeToString()
          MalJson.decodeFromString(Tokens.serializer(), json)
        }
      } catch (e: Exception) {
        // A key reset (e.g. new lock screen) makes old ciphertext unreadable: start signed out.
        Log.w(TAG, "stored tokens unreadable, signing out", e)
        file.delete()
        null
      }

    private fun key(): SecretKey {
      val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
      (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
      return KeyGenerator
        .getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        .apply {
          init(
            KeyGenParameterSpec
              .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
              .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
              .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
              .setKeySize(256)
              .build(),
          )
        }.generateKey()
    }

    private companion object {
      const val TAG = "TokenStore"
      const val KEYSTORE = "AndroidKeyStore"
      const val ALIAS = "mal_tokens"
      const val TRANSFORMATION = "AES/GCM/NoPadding"
      const val IV_SIZE = 12
    }
  }
