package br.com.keysed.kits.exemplo

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.content.pm.PackageManager.PERMISSION_DENIED
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Looper
import android.provider.MediaStore
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.core.content.IntentCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.keysed.devicekit.BleDevice
import br.com.keysed.devicekit.BluetoothKit
import br.com.keysed.devicekit.GeoPoint
import br.com.keysed.devicekit.LocationKit
import br.com.keysed.devicekit.PhotoKit
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File

/**
 * Gera as imagens do README (pasta docs/ na raiz do repositório) a partir do app de exemplo.
 * Rodar: ./gradlew :exemplo:testDebugUnitTest --tests "*VitrineTest" -Proborazzi.test.record=true
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "pt-rBR-w411dp-h1500dp-xxhdpi")
class VitrineTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun conteudo(a: Activity) = ((a.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ScrollView).getChildAt(0) as ViewGroup)
    private fun cartao(a: Activity, i: Int) = conteudo(a).getChildAt(i + 2)   // 0 = título, 1 = subtítulo

    /** Uma "foto" desenhada pelo teste, no lugar do app de câmera. */
    private fun fotografar(arquivo: File) = arquivo.outputStream().use { out ->
        val bmp = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, 600f, 600f, Paint().apply { shader = LinearGradient(0f, 0f, 0f, 600f, Color.rgb(255, 140, 60), Color.rgb(120, 60, 160), Shader.TileMode.CLAMP) })
        c.drawCircle(300f, 330f, 110f, Paint().apply { color = Color.rgb(255, 230, 120) })
        c.drawRect(0f, 420f, 600f, 600f, Paint().apply { color = Color.rgb(30, 90, 140) })
        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
    }

    @Test
    fun vitrine() {
        PhotoKit.uriFor = { _, f -> Uri.fromFile(f) }
        // rede: Wi-Fi com internet; Bluetooth: três aparelhos falsos por perto
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java)
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, org.robolectric.shadows.ShadowNetworkCapabilities.newInstance().also { c ->
            shadowOf(c).addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI)
            listOf(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET, android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED, android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED).forEach { shadowOf(c).addCapability(it) }
        })
        shadowOf(app.packageManager).setSystemFeature(android.content.pm.PackageManager.FEATURE_BLUETOOTH_LE, true)
        shadowOf(app.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter).setEnabled(true)
        shadowOf(app).grantPermissions(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
        BluetoothKit.source = { _, onDevice ->
            listOf(BleDevice("AA:BB:CC:DD:EE:01", "Pulseira Fit", -48), BleDevice("AA:BB:CC:DD:EE:02", "Balança", -71), BleDevice("AA:BB:CC:DD:EE:03", null, -90)).forEach(onDevice); {}
        }
        LocationKit.source = { _, precise -> GeoPoint(-23.9709, -46.3330, 8f, precise) }   // GPS falso: Canal 3, Santos
        ActivityScenario.launch(MainActivity::class.java).use { c ->
            lateinit var a: MainActivity
            c.onActivity { a = it }
            captureScreenRoboImage("../docs/00_inicio.png")

            // 1) Câmera: o teste faz o papel do app de câmera e grava no destino que a PhotoKit escolheu
            a.binding.btnFoto.performClick()
            val pedido = shadowOf(a).nextStartedActivityForResult.intent
            val destino = IntentCompat.getParcelableExtra(pedido, MediaStore.EXTRA_OUTPUT, Uri::class.java)!!
            fotografar(File(destino.path!!))
            shadowOf(a).receiveResult(pedido, Activity.RESULT_OK, null); idle()
            println("Câmera: ${pedido.action} → \"${a.binding.status.text}\" · arquivo em ${File(destino.path!!).parentFile!!.name}/")

            // 2) Localização: 1ª negativa, depois a explicação da lib aparece antes do novo pedido
            a.binding.btnLocal.performClick(); idle()
            shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION, true)
            val p1 = shadowOf(a).lastRequestedPermission
            @Suppress("DEPRECATION") a.onRequestPermissionsResult(p1.requestCode, p1.requestedPermissions, IntArray(p1.requestedPermissions.size) { PERMISSION_DENIED }); idle()
            a.binding.btnLocal.performClick(); idle()
            captureScreenRoboImage("../docs/02_explicacao.png")
            println("Explicação: \"${shadowOf(ShadowAlertDialog.getLatestAlertDialog()).message}\"")
            ShadowAlertDialog.getLatestAlertDialog().dismiss()

            // 3) Usuário liberou: posição + notificação
            shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, POST_NOTIFICATIONS)
            a.binding.btnLocal.performClick(); idle()
            val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
            println("Localização: \"${a.binding.status.text}\" · notificação: \"${n.lastOrNull()?.let { shadowOf(it).contentTitle }}\"")
            cartao(a, 0).captureRoboImage("../docs/01_devicekit.png")

            // 4) DeviceKit 1.1: rede e Bluetooth
            cartao(a, 1).captureRoboImage("../docs/07_rede.png")
            println("Rede: ${a.binding.rede.text}")
            a.binding.btnBluetooth.performClick(); idle()
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(6))
            cartao(a, 2).captureRoboImage("../docs/08_bluetooth.png")
            println("Bluetooth: ${a.binding.btStatus.text}")

            // 5) UtilKit: máscaras, validação, dinheiro e Pix
            a.binding.cpf.setText("52998224725"); idle()
            println("CPF digitado 52998224725 → ${a.binding.cpf.text} · ${a.binding.docStatus.text}")
            a.binding.cep.setText("11015000"); idle()
            println("CEP digitado 11015000 → ${a.binding.cep.text} · ${a.binding.docStatus.text}")
            cartao(a, 3).captureRoboImage("../docs/03_mascaras.png")
            cartao(a, 4).captureRoboImage("../docs/04_dinheiro.png")
            println(a.binding.total.text)
            a.binding.btnPix.performClick(); idle()
            cartao(a, 5).captureRoboImage("../docs/05_pix.png")
            println("Pix: ${a.binding.pixCode.text}")
            conteudo(a).captureRoboImage("../docs/06_app_completo.png")
        }
    }
}
