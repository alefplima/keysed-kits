package br.com.keysed.devicekit

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.annotation.VisibleForTesting
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Um aparelho Bluetooth Low Energy encontrado na busca. [rssi]: força do sinal em dBm (mais perto de 0 = mais perto). */
data class BleDevice(val address: String, val name: String?, val rssi: Int)

sealed interface BluetoothScanResult {
    /** Busca terminada. A lista vem do sinal mais forte para o mais fraco (pode vir vazia). */
    data class Found(val devices: List<BleDevice>) : BluetoothScanResult
    data class PermissionDenied(val permanently: Boolean) : BluetoothScanResult
    /** O usuário não quis ligar o Bluetooth. */
    data object BluetoothOff : BluetoothScanResult
    /** O aparelho não tem Bluetooth Low Energy (alguns emuladores, por exemplo). */
    data object Unsupported : BluetoothScanResult
}

/**
 * Busca aparelhos Bluetooth Low Energy por perto: confere o hardware, pede as permissões certas
 * para cada versão do Android, pede para ligar o Bluetooth e devolve a lista.
 *
 * ```
 * private val bluetooth = BluetoothKit(this)
 * bluetooth.scan(seconds = 5, rationale = "Para achar a sua pulseira") { result -> }
 * ```
 * Declare no AndroidManifest.xml:
 * ```
 * <uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />
 * <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
 * <uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />
 * <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />
 * <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30" />
 * ```
 * Crie como propriedade da Activity/Fragment.
 */
class BluetoothKit private constructor(private val host: Host, private val permissions: PermissionKit) {

    constructor(activity: ComponentActivity) : this(Host.of(activity), PermissionKit(activity))
    constructor(fragment: Fragment) : this(Host.of(fragment), PermissionKit(fragment))

    private var afterEnable: ((Boolean) -> Unit)? = null
    private val enabler = host.caller.registerForActivityResult(StartActivityForResult()) { r ->
        afterEnable?.invoke(r.resultCode == Activity.RESULT_OK || isEnabled(host.activity())); afterEnable = null
    }
    private var running: Job? = null
    private var stopScan: (() -> Unit)? = null

    /**
     * Procura aparelhos por [seconds] segundos. [onDevice] é chamado a cada aparelho novo (para mostrar a lista crescendo);
     * [onResult], no fim, com todos.
     */
    fun scan(
        seconds: Int = 5,
        rationale: String? = null,
        onDevice: (BleDevice) -> Unit = {},
        onResult: (BluetoothScanResult) -> Unit,
    ) {
        val ctx = host.activity()
        if (!isSupported(ctx)) { onResult(BluetoothScanResult.Unsupported); return }
        permissions.request(*requiredPermissions(), rationale = rationale) { p ->
            when (p) {
                PermissionResult.Granted -> ensureEnabled { on ->
                    if (on) run(seconds, onDevice, onResult) else onResult(BluetoothScanResult.BluetoothOff)
                }
                is PermissionResult.Partial -> onResult(BluetoothScanResult.PermissionDenied(permanently = false))
                is PermissionResult.Denied -> onResult(BluetoothScanResult.PermissionDenied(p.permanently))
            }
        }
    }

    /** Interrompe a busca agora; onResult é chamado com o que já foi encontrado. */
    fun stop() { stopScan?.invoke() }

    private fun ensureEnabled(then: (Boolean) -> Unit) {
        if (isEnabled(host.activity())) { then(true); return }
        afterEnable = then
        enabler.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
    }

    private fun run(seconds: Int, onDevice: (BleDevice) -> Unit, onResult: (BluetoothScanResult) -> Unit) {
        stop()
        val found = LinkedHashMap<String, BleDevice>()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        val cancel = source(host.activity()) { d ->
            main.post {
                val novo = d.address !in found
                found[d.address] = d.copy(name = d.name ?: found[d.address]?.name)
                if (novo) onDevice(d)
            }
        }
        var finished = false
        val finish = {
            if (!finished) {
                finished = true
                runCatching { cancel() }
                stopScan = null
                onResult(BluetoothScanResult.Found(found.values.sortedByDescending { it.rssi }))
            }
        }
        stopScan = { main.post { finish(); running?.cancel() } }
        running = host.owner.lifecycleScope.launch {
            try {
                delay(seconds * 1000L); finish()
            } finally {
                // a tela foi fechada no meio da busca: desliga o rádio sem chamar onResult
                if (!finished) { finished = true; runCatching { cancel() }; stopScan = null }
            }
        }
    }

    companion object {
        /** O aparelho tem Bluetooth Low Energy? */
        fun isSupported(context: Context) =
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) && adapter(context) != null

        /** O Bluetooth está ligado? (false também quando não há Bluetooth.) */
        @SuppressLint("MissingPermission")
        fun isEnabled(context: Context) = runCatching { adapter(context)?.isEnabled == true }.getOrDefault(false)

        /** As permissões que a busca pede nesta versão do Android. */
        fun requiredPermissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            else arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_FINE_LOCATION)

        private fun adapter(context: Context): BluetoothAdapter? =
            context.getSystemService(BluetoothManager::class.java)?.adapter

        /**
         * De onde vêm os aparelhos: recebe cada um em onDevice e devolve a função que para a busca.
         * Trocável em testes: BluetoothKit.source = { _, onDevice -> onDevice(BleDevice("AA:BB:CC:DD:EE:01", "Pulseira", -48)); {} }
         */
        @VisibleForTesting
        var source: (Context, (BleDevice) -> Unit) -> (() -> Unit) = { ctx, onDevice -> bleScan(ctx, onDevice) }

        @SuppressLint("MissingPermission")
        private fun bleScan(ctx: Context, onDevice: (BleDevice) -> Unit): () -> Unit {
            val scanner = adapter(ctx)?.bluetoothLeScanner ?: return {}
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val name = result.scanRecord?.deviceName ?: runCatching { result.device.name }.getOrNull()
                    onDevice(BleDevice(result.device.address, name, result.rssi))
                }
                override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach { onScanResult(0, it) }
            }
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            scanner.startScan(null, settings, callback)
            return { runCatching { scanner.stopScan(callback) } }
        }
    }
}
