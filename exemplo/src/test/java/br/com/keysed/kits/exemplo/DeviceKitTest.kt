package br.com.keysed.kits.exemplo

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.PERMISSION_DENIED
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.IntentCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.keysed.devicekit.GeoPoint
import br.com.keysed.devicekit.LocationKit
import br.com.keysed.devicekit.NotifyKit
import br.com.keysed.devicekit.PhotoKit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeviceKitTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun abrir(bloco: (ActivityScenario<MainActivity>, MainActivity) -> Unit) =
        ActivityScenario.launch(MainActivity::class.java).use { c -> lateinit var a: MainActivity; c.onActivity { a = it }; bloco(c, a) }

    /** O teste faz o papel do usuário no diálogo de permissão do sistema. */
    private fun responder(a: Activity, vararg resposta: Pair<String, Boolean>) {
        val pedido = shadowOf(a).lastRequestedPermission
        resposta.filter { it.second }.forEach { shadowOf(app).grantPermissions(it.first) }
        val notas = pedido.requestedPermissions.map { p -> if (resposta.toMap()[p] == true) PERMISSION_GRANTED else PERMISSION_DENIED }
        @Suppress("DEPRECATION")
        a.onRequestPermissionsResult(pedido.requestCode, pedido.requestedPermissions, notas.toIntArray())
        // como o sistema faz ao entregar a resposta: o pedido deixa de estar "em andamento"
        Activity::class.java.getDeclaredField("mHasCurrentPermissionsRequest").apply { isAccessible = true }.setBoolean(a, false)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun fotoECancelamento() {
        PhotoKit.uriFor = { _, f -> Uri.fromFile(f) }   // Robolectric no Windows
        abrir { _, a ->
            a.binding.btnFoto.performClick()
            val pedido = shadowOf(a).nextStartedActivityForResult.intent
            val destino = IntentCompat.getParcelableExtra(pedido, MediaStore.EXTRA_OUTPUT, Uri::class.java)!!
            File(destino.path!!).outputStream().use { Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
            shadowOf(a).receiveResult(pedido, Activity.RESULT_OK, null)
            a.binding.btnFoto.performClick()
            shadowOf(a).receiveResult(shadowOf(a).nextStartedActivityForResult.intent, Activity.RESULT_CANCELED, null)
            println("Câmera: ${pedido.action} · depois de 1 foto e 1 cancelamento: ${PhotoKit.photosDir(a).list()!!.size} arquivo(s) · \"${a.binding.status.text}\"")
            assertEquals(1, PhotoKit.photosDir(a).list()!!.size)
        }
        val provider = app.packageManager.resolveContentProvider("${app.packageName}.devicekit", PackageManager.MATCH_ALL)
        println("Provider mesclado no app: ${provider?.name}")
    }

    @Test
    fun localizacaoNegadaDuasVezesEDepoisConcedida() {
        LocationKit.source = { _, precise -> GeoPoint(-23.9709, -46.3330, 8f, precise) }   // GPS falso: Canal 3
        abrir { _, a ->
            a.binding.btnLocal.performClick()
            println("Pedido: ${shadowOf(a).lastRequestedPermission.requestedPermissions.joinToString { it.substringAfterLast('.') }}")
            shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION, true)
            responder(a, ACCESS_FINE_LOCATION to false, ACCESS_COARSE_LOCATION to false)
            println("1ª negativa → ${a.binding.status.text}")

            a.binding.btnLocal.performClick()   // agora há explicação antes
            val dialogo = ShadowAlertDialog.getLatestAlertDialog()
            println("Explicação mostrada: \"${shadowOf(dialogo).message}\"")
            dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()   // o clique em Continuar dispara o novo pedido
            shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION, false)
            responder(a, ACCESS_FINE_LOCATION to false, ACCESS_COARSE_LOCATION to false)
            println("2ª negativa → ${a.binding.status.text}")
            assertTrue(a.binding.status.text.contains("Configurações"))

            shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION)   // usuário liberou só a aproximada nas Configurações
            a.binding.btnLocal.performClick()
            shadowOf(Looper.getMainLooper()).idle()
            println("Pede de novo só a que falta: ${shadowOf(a).lastRequestedPermission.requestedPermissions.joinToString { it.substringAfterLast('.') }}")
            responder(a, ACCESS_FINE_LOCATION to false)   // negada de vez: o sistema recusa sozinho, sem diálogo
            println("Só aproximada → ${a.binding.status.text}")
            assertTrue(a.binding.status.text.contains("aproximado"))
        }
    }

    @Test
    fun notificacao() {
        LocationKit.source = { _, precise -> GeoPoint(-23.9709, -46.3330, 8f, precise) }
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
        abrir { _, a ->
            println("Pode notificar sem a permissão? ${NotifyKit.canNotify(a)} · show() devolve: ${NotifyKit.show(a, "t", "x")}")
            a.binding.btnLocal.performClick()
            shadowOf(Looper.getMainLooper()).idle()
            responder(a, POST_NOTIFICATIONS to true)
            val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
            val canal = app.getSystemService(NotificationManager::class.java).getNotificationChannel(NotifyKit.DEFAULT_CHANNEL)
            println("Tela: ${a.binding.status.text}")
            println("Notificação: \"${shadowOf(n.single()).contentTitle}\" no canal \"${canal.name}\"")
            assertEquals(1, n.size)
        }
    }
}
