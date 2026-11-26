package br.com.keysed.devicekit

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

enum class NetworkType { WIFI, CELLULAR, ETHERNET, OTHER, NONE }

/**
 * Como está a conexão agora.
 * [online]: há internet de verdade (o Android testou). Wi-Fi conectado sem internet, como o de hotel antes do login, dá false.
 * [metered]: a rede é tarifada (dados móveis, roteador do celular). Bom para adiar downloads grandes.
 */
data class NetworkStatus(val online: Boolean, val type: NetworkType, val metered: Boolean) {
    companion object {
        val OFFLINE = NetworkStatus(online = false, type = NetworkType.NONE, metered = false)
    }
}

/**
 * Internet: tem ou não tem, Wi-Fi ou dados móveis, e aviso quando muda.
 *
 * ```
 * if (!NetworkKit.isOnline(this)) aviso.text = "Sem internet"
 *
 * NetworkKit.watch(this) { s ->           // na Activity: só observa enquanto a tela está visível
 *     faixa.isVisible = !s.online
 * }
 * ```
 * A permissão ACCESS_NETWORK_STATE é normal (sem diálogo) e já vem no Manifest da lib.
 */
object NetworkKit {

    /** Situação atual da rede padrão do aparelho. */
    fun status(context: Context): NetworkStatus {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return NetworkStatus.OFFLINE
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) } ?: return NetworkStatus.OFFLINE
        return from(caps)
    }

    /** true se há internet agora. */
    fun isOnline(context: Context) = status(context).online

    /** Fluxo com a situação atual e cada mudança (repetições seguidas são ignoradas). Para ViewModel ou Compose. */
    fun observe(context: Context): Flow<NetworkStatus> = callbackFlow {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
        if (cm == null) { trySend(NetworkStatus.OFFLINE); close(); return@callbackFlow }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { trySend(from(caps)) }
            override fun onLost(network: Network) { trySend(NetworkStatus.OFFLINE) }
            override fun onUnavailable() { trySend(NetworkStatus.OFFLINE) }
        }
        trySend(status(context))
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }.distinctUntilChanged()

    /**
     * Chama [onChange] com a situação atual e a cada mudança, só enquanto a tela está visível (STARTED).
     * Na Activity: `NetworkKit.watch(this) { }`. No Fragment: `NetworkKit.watch(viewLifecycleOwner, requireContext()) { }`.
     */
    fun watch(owner: LifecycleOwner, context: Context, onChange: (NetworkStatus) -> Unit): Job =
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) { observe(context).collect { onChange(it) } }
        }

    fun <T> watch(activity: T, onChange: (NetworkStatus) -> Unit): Job where T : LifecycleOwner, T : Context =
        watch(activity, activity, onChange)

    internal fun from(caps: NetworkCapabilities): NetworkStatus {
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
            else -> NetworkType.OTHER
        }
        val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return NetworkStatus(online, type, metered)
    }
}
