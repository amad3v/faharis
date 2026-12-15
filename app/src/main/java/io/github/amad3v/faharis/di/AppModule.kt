package io.github.amad3v.faharis.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.amad3v.faharis.BuildConfig
import io.github.amad3v.faharis.data.Connectivity
import io.github.amad3v.faharis.data.NetworkConnectivity
import io.github.amad3v.faharis.data.PrefsSyncTimeStore
import io.github.amad3v.faharis.data.SyncTimeStore
import io.github.amad3v.faharis.data.auth.KeystoreTokenStore
import io.github.amad3v.faharis.data.auth.MalOAuth
import io.github.amad3v.faharis.data.auth.TokenStore
import io.github.amad3v.faharis.data.local.LibraryDao
import io.github.amad3v.faharis.data.local.MalDatabase
import io.github.amad3v.faharis.data.local.OutboxDao
import io.github.amad3v.faharis.data.remote.MalApi
import io.github.amad3v.faharis.data.remote.MalAuthInterceptor
import io.github.amad3v.faharis.data.remote.MalJson
import io.github.amad3v.faharis.data.remote.TokenRefreshAuthenticator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.create
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * A scope that lives as long as the app, for work that must outlive a screen (sending a staged change).
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
  @Provides
  @Singleton
  @ApplicationScope
  fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  @Provides fun clock(): Clock = Clock.systemDefaultZone()

  @Provides
  @Singleton
  fun baseClient(): OkHttpClient =
    OkHttpClient
      .Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .build()

  @Provides
  @Singleton
  fun oauth(client: OkHttpClient): MalOAuth = MalOAuth(client, BuildConfig.MAL_CLIENT_ID, BuildConfig.MAL_REDIRECT_URI)

  @Provides
  @Singleton
  fun api(
    client: OkHttpClient,
    tokens: TokenStore,
    oauth: MalOAuth,
  ): MalApi {
    val apiClient =
      client
        .newBuilder()
        .addInterceptor(MalAuthInterceptor(tokens, BuildConfig.MAL_CLIENT_ID))
        .authenticator(TokenRefreshAuthenticator(tokens, oauth))
        .build()
    return Retrofit
      .Builder()
      .baseUrl(MalApi.BASE_URL)
      .client(apiClient)
      .addConverterFactory(MalJson.asConverterFactory("application/json".toMediaType()))
      .build()
      .create()
  }

  @Provides
  @Singleton
  fun database(
    @ApplicationContext context: Context,
  ): MalDatabase =
    Room
      .databaseBuilder(context, MalDatabase::class.java, "faharis.db")
      // Below version 5 a cache of MAL, dropped and synced again on a schema change (see MalDatabase).
      .fallbackToDestructiveMigration(dropAllTables = true)
      .build()

  @Provides fun libraryDao(db: MalDatabase): LibraryDao = db.libraryDao()

  @Provides fun outboxDao(db: MalDatabase): OutboxDao = db.outboxDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
  @Binds abstract fun tokenStore(impl: KeystoreTokenStore): TokenStore

  @Binds abstract fun syncTimeStore(impl: PrefsSyncTimeStore): SyncTimeStore

  @Binds abstract fun connectivity(impl: NetworkConnectivity): Connectivity
}
