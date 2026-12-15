package io.github.amad3v.faharis.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether the device can reach the internet, as it changes.
 */
interface Connectivity {
  val online: Flow<Boolean>
}

/**
 * The platform's own view of the default network (ConnectivityManager, no Google services): online once a network
 * is up and validated as reaching the internet, offline when it goes.
 */
@Singleton
class NetworkConnectivity
  @Inject
  constructor(
    @ApplicationContext context: Context,
  ) : Connectivity {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    override val online: Flow<Boolean> =
      callbackFlow {
        val callback =
          object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(
              network: Network,
              caps: NetworkCapabilities,
            ) {
              trySend(
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                  caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
              )
            }

            override fun onLost(network: Network) {
              trySend(false)
            }
          }
        trySend(false)
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
      }.distinctUntilChanged()
  }
