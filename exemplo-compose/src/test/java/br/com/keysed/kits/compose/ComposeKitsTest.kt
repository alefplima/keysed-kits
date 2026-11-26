package br.com.keysed.kits.compose

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Activity
import android.app.Application
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.keysed.devicekit.BleDevice
import br.com.keysed.devicekit.BluetoothKit
import br.com.keysed.devicekit.GeoPoint
import br.com.keysed.devicekit.LocationKit
import br.com.keysed.devicekit.PhotoKit
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.File
import java.time.Duration

/**
 * O app em Compose usando as mesmas kits. Gera docs/compose_*.png:
 * ./gradlew :exemplo-compose:testDebugUnitTest -Proborazzi.test.record=true
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "pt-rBR-w411dp-h1600dp-xxhdpi")
class ComposeKitsTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before fun aparelhoFalso() {
        PhotoKit.uriFor = { _, f -> Uri.fromFile(f) }                                        // Robolectric no Windows
        LocationKit.source = { _, precise -> GeoPoint(-23.9709, -46.3330, 8f, precise) }    // GPS falso: Canal 3, Santos
        BluetoothKit.source = { _, onDevice ->
            listOf(BleDevice("AA:BB:CC:DD:EE:03", null, -90), BleDevice("AA:BB:CC:DD:EE:02", "Balança", -71), BleDevice("AA:BB:CC:DD:EE:01", "Pulseira Fit", -48)).forEach(onDevice); {}
        }
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE, true)
        shadowOf(app.getSystemService(BluetoothManager::class.java).adapter).setEnabled(true)
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, POST_NOTIFICATIONS, BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
        val cm = app.getSystemService(ConnectivityManager::class.java)
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, ShadowNetworkCapabilities.newInstance().also { c ->
            shadowOf(c).addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            listOf(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_VALIDATED, NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                .forEach { shadowOf(c).addCapability(it) }
        })
    }

    private fun fotografar(arquivo: File) = arquivo.outputStream().use { out ->
        val bmp = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, 600f, 600f, Paint().apply { shader = LinearGradient(0f, 0f, 0f, 600f, Color.rgb(255, 140, 60), Color.rgb(120, 60, 160), Shader.TileMode.CLAMP) })
        c.drawCircle(300f, 330f, 110f, Paint().apply { color = Color.rgb(255, 230, 120) })
        c.drawRect(0f, 420f, 600f, 600f, Paint().apply { color = Color.rgb(30, 90, 140) })
        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
    }

    private fun texto(t: String) = compose.onNodeWithText(t, substring = true).assertIsDisplayed()

    @Test
    fun mesmasKitsEmCompose() {
        val a = compose.activity
        compose.onRoot().captureRoboImage("../docs/compose_00_inicio.png")

        // Câmera: o teste faz o papel do app de câmera
        compose.onNodeWithText("Câmera").performClick()
        val pedido = shadowOf(a).nextStartedActivityForResult.intent
        fotografar(File(IntentCompat.getParcelableExtra(pedido, MediaStore.EXTRA_OUTPUT, Uri::class.java)!!.path!!))
        shadowOf(a).receiveResult(pedido, Activity.RESULT_OK, null)
        compose.waitForIdle()
        texto("Foto pronta"); println("Câmera: ${pedido.action} → Foto pronta")

        // Localização (permissão já concedida) + notificação
        compose.onNodeWithText("Onde estou?").performClick()
        shadowOf(Looper.getMainLooper()).idle(); compose.waitForIdle()
        texto("Você está a 311 m do Gonzaga"); println("Localização: Você está a 311 m do Gonzaga")

        // Rede, observada como estado
        texto("Online por Wi-Fi"); println("Rede: ✓ Online por Wi-Fi")

        // Bluetooth: 5 s de busca
        compose.onNodeWithText("Procurar aparelhos").performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(6)); compose.waitForIdle()
        texto("3 aparelho(s); mais perto: Pulseira Fit"); println("Bluetooth: 3 aparelho(s); mais perto: Pulseira Fit")

        // Máscaras: o teste digita só números
        compose.onNodeWithTag("cpf").performScrollTo().performTextInput("52998224725")
        compose.onNodeWithTag("cep").performScrollTo().performTextInput("11015000")
        texto("529.982.247-25"); texto("11015-000"); texto("✓ CPF válido  ·  ✓ CEP válido")
        println("Digitado 52998224725 e 11015000 → 529.982.247-25 · 11015-000 · ✓ CPF válido  ·  ✓ CEP válido")

        // Pix
        compose.onNodeWithText("Gerar Pix de R$ 25,90").performScrollTo().performClick()
        compose.waitForIdle()
        texto("br.gov.bcb.pix"); println("Pix gerado na tela")

        compose.onRoot().captureRoboImage("../docs/compose_01_app_completo.png")
        compose.onNodeWithTag("cartao_mascaras").captureRoboImage("../docs/compose_02_mascaras.png")
    }
}
