package br.com.keysed.kits.exemplo

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.BLUETOOTH
import android.Manifest.permission.BLUETOOTH_ADMIN
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.app.Activity
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.content.pm.PackageManager.PERMISSION_DENIED
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.keysed.devicekit.BleDevice
import br.com.keysed.devicekit.BluetoothKit
import br.com.keysed.devicekit.NetworkKit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.time.Duration

/** DeviceKit 1.1: NetworkKit, BluetoothKit e as permissões que só existem em algumas versões do Android. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeviceKit11Test {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val cm get() = app.getSystemService(ConnectivityManager::class.java)
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    /** Responde ao diálogo de permissão como o sistema: entrega a resposta e encerra o pedido em andamento. */
    private fun responder(a: Activity, vararg notas: Int) {
        val p = shadowOf(a).lastRequestedPermission
        @Suppress("DEPRECATION") a.onRequestPermissionsResult(p.requestCode, p.requestedPermissions, notas)
        Activity::class.java.getDeclaredField("mHasCurrentPermissionsRequest").apply { isAccessible = true }.setBoolean(a, false)
        idle()
    }

    private fun rede(vararg transportes: Int, internet: Boolean = true, tarifada: Boolean = false) =
        ShadowNetworkCapabilities.newInstance().also { c ->
            transportes.forEach { shadowOf(c).addTransportType(it) }
            if (internet) { shadowOf(c).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET); shadowOf(c).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) }
            if (!tarifada) shadowOf(c).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }

    private val pulseira = BleDevice("AA:BB:CC:DD:EE:01", "Pulseira", -48)
    private val balanca = BleDevice("AA:BB:CC:DD:EE:02", "Balança", -71)
    private val semNome = BleDevice("AA:BB:CC:DD:EE:03", null, -90)

    @Before fun bluetoothFalso() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE, true)
        BluetoothKit.source = { _, onDevice -> listOf(semNome, balanca, pulseira, balanca).forEach(onDevice); {} }
    }

    @Test
    fun redeMudandoComATelaAberta() {
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, rede(NetworkCapabilities.TRANSPORT_WIFI))
        ActivityScenario.launch(MainActivity::class.java).use { c ->
            lateinit var a: MainActivity; c.onActivity { a = it }; idle()
            println("Ao abrir: ${NetworkKit.status(a)} → \"${a.binding.rede.text}\"")
            assertEquals("✓ Online por Wi-Fi", a.binding.rede.text.toString())

            val callbacks = shadowOf(cm).networkCallbacks
            println("Callbacks registrados enquanto a tela está visível: ${callbacks.size}")
            callbacks.forEach { it.onCapabilitiesChanged(cm.activeNetwork!!, rede(NetworkCapabilities.TRANSPORT_WIFI, internet = false)) }; idle()
            println("Wi-Fi do hotel, sem login → \"${a.binding.rede.text}\"")
            assertEquals("✗ Conectado, mas sem internet", a.binding.rede.text.toString())
            callbacks.forEach { it.onCapabilitiesChanged(cm.activeNetwork!!, rede(NetworkCapabilities.TRANSPORT_CELLULAR, tarifada = true)) }; idle()
            println("Saiu do hotel, 4G → \"${a.binding.rede.text}\"")
            assertEquals("✓ Online por dados móveis (tarifada)", a.binding.rede.text.toString())
            callbacks.forEach { it.onLost(cm.activeNetwork!!) }; idle()
            println("Túnel → \"${a.binding.rede.text}\"")
            assertEquals("✗ Sem internet", a.binding.rede.text.toString())

            c.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); idle()
            println("Tela em segundo plano: ${shadowOf(cm).networkCallbacks.size} callback(s) (não gasta bateria)")
            assertTrue(shadowOf(cm).networkCallbacks.isEmpty())
        }
    }

    @Test
    fun bluetoothAndroid12PedeLigarEBusca() {
        shadowOf(app.getSystemService(BluetoothManager::class.java).adapter).setEnabled(false)
        ActivityScenario.launch(MainActivity::class.java).use { c ->
            lateinit var a: MainActivity; c.onActivity { a = it }
            a.binding.btnBluetooth.performClick(); idle()
            val pedido = shadowOf(a).lastRequestedPermission
            println("Android ${android.os.Build.VERSION.SDK_INT} pede: ${pedido.requestedPermissions.joinToString { it.substringAfterLast('.') }}")
            assertEquals(listOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT), pedido.requestedPermissions.toList())
            shadowOf(app).grantPermissions(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
            @Suppress("DEPRECATION") a.onRequestPermissionsResult(pedido.requestCode, pedido.requestedPermissions, intArrayOf(PERMISSION_GRANTED, PERMISSION_GRANTED)); idle()

            val ligar = shadowOf(a).nextStartedActivityForResult
            println("Bluetooth desligado → abre: ${ligar.intent.action}")
            assertEquals(BluetoothAdapter.ACTION_REQUEST_ENABLE, ligar.intent.action)
            shadowOf(app.getSystemService(BluetoothManager::class.java).adapter).setEnabled(true)
            shadowOf(a).receiveResult(ligar.intent, Activity.RESULT_OK, null); idle()
            println("Durante a busca: \"${a.binding.btStatus.text}\" · lista:\n${a.binding.btLista.text}")
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(6))
            println("Depois de 5 s: \"${a.binding.btStatus.text}\"")
            assertEquals("3 aparelho(s); mais perto: Pulseira", a.binding.btStatus.text.toString())
        }
    }

    @Test
    fun bluetoothRecusadoNaoEhNegado() {
        shadowOf(app).grantPermissions(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
        shadowOf(app.getSystemService(BluetoothManager::class.java).adapter).setEnabled(false)
        ActivityScenario.launch(MainActivity::class.java).use { c ->
            lateinit var a: MainActivity; c.onActivity { a = it }
            a.binding.btnBluetooth.performClick(); idle()
            shadowOf(a).receiveResult(shadowOf(a).nextStartedActivityForResult.intent, Activity.RESULT_CANCELED, null); idle()
            println("Usuário não quis ligar → \"${a.binding.btStatus.text}\"")
            assertEquals("O Bluetooth ficou desligado", a.binding.btStatus.text.toString())
        }
    }

    @Test
    fun semBluetoothLE() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE, false)
        ActivityScenario.launch(MainActivity::class.java).use { c ->
            lateinit var a: MainActivity; c.onActivity { a = it }
            a.binding.btnBluetooth.performClick(); idle()
            println("Aparelho sem BLE → \"${a.binding.btStatus.text}\" (nenhum diálogo aberto: ${shadowOf(a).lastRequestedPermission == null})")
            assertEquals("Este aparelho não tem Bluetooth LE", a.binding.btStatus.text.toString())
        }
    }

    @Test
    @Config(sdk = [30])
    fun bluetoothNoAndroid11PedeLocalizacaoENaoBluetoothScan() {
        shadowOf(app).grantPermissions(BLUETOOTH, BLUETOOTH_ADMIN)   // permissões normais: o Android concede na instalação
        shadowOf(app.getSystemService(BluetoothManager::class.java).adapter).setEnabled(true)
        ActivityScenario.launch(MainActivity::class.java).use { c ->
            lateinit var a: MainActivity; c.onActivity { a = it }
            a.binding.btnBluetooth.performClick(); idle()
            val pedido = shadowOf(a).lastRequestedPermission
            println("Android ${android.os.Build.VERSION.SDK_INT} pede: ${pedido.requestedPermissions.joinToString { it.substringAfterLast('.') }}")
            assertEquals(listOf(ACCESS_FINE_LOCATION), pedido.requestedPermissions.toList())
            assertFalse(BLUETOOTH_SCAN in pedido.requestedPermissions)
            shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
            @Suppress("DEPRECATION") a.onRequestPermissionsResult(pedido.requestCode, pedido.requestedPermissions, intArrayOf(PERMISSION_GRANTED)); idle()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(6))
            println("Busca no Android 11: \"${a.binding.btStatus.text}\"")
            assertEquals("3 aparelho(s); mais perto: Pulseira", a.binding.btStatus.text.toString())
        }
    }

    @Test
    fun negadoNoAndroid12() {
        shadowOf(app.getSystemService(BluetoothManager::class.java).adapter).setEnabled(true)
        ActivityScenario.launch(MainActivity::class.java).use { c ->
            lateinit var a: MainActivity; c.onActivity { a = it }
            a.binding.btnBluetooth.performClick(); idle()
            shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(BLUETOOTH_SCAN, true)   // 1ª recusa: o Android ainda deixa perguntar
            responder(a, PERMISSION_DENIED, PERMISSION_DENIED)
            println("1ª negativa → \"${a.binding.btStatus.text}\"")
            assertEquals("Sem permissão de Bluetooth", a.binding.btStatus.text.toString())

            a.binding.btnBluetooth.performClick(); idle()
            val dialogo = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
            println("2ª tentativa mostra antes: \"${shadowOf(dialogo).message}\"")
            dialogo.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
            shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(BLUETOOTH_SCAN, false)  // 2ª recusa: definitiva
            responder(a, PERMISSION_DENIED, PERMISSION_DENIED)
            println("2ª negativa → \"${a.binding.btStatus.text}\"")
            assertTrue(a.binding.btStatus.text.contains("Configurações"))
        }
    }
}
