package br.com.keysed.kits.compose

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.com.keysed.devicekit.BleDevice
import br.com.keysed.devicekit.BluetoothKit
import br.com.keysed.devicekit.BluetoothScanResult
import br.com.keysed.devicekit.GeoPoint
import br.com.keysed.devicekit.LocationKit
import br.com.keysed.devicekit.LocationResult
import br.com.keysed.devicekit.NotifyKit
import br.com.keysed.devicekit.PermissionKit
import br.com.keysed.devicekit.PhotoKit

/**
 * O mesmo app do módulo `exemplo`, em Jetpack Compose.
 * As kits continuam sendo PROPRIEDADES da Activity: com Compose ou com XML, o Android exige registrar
 * os pedidos (câmera, permissões) antes de a tela aparecer. A tela (Tela.kt) só recebe estado e ações.
 */
class MainActivity : ComponentActivity() {

    // estado que as kits atualizam; o Compose redesenha sozinho quando muda
    private var foto by mutableStateOf<Bitmap?>(null)
    private var status by mutableStateOf("Toque em um botão para começar")
    private var btStatus by mutableStateOf("")
    private val aparelhos = mutableStateListOf<BleDevice>()

    private val photos = PhotoKit(this, onCancel = { status = "Nenhuma foto" }) { uri -> foto = carregar(uri); status = "Foto pronta" }
    private val permissions = PermissionKit(this)
    private val location = LocationKit(this)
    private val bluetooth = BluetoothKit(this)

    private val gonzaga = GeoPoint(-23.9681, -46.3333)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Tela(
                foto = foto,
                status = status,
                btStatus = btStatus,
                aparelhos = aparelhos,
                aoTirarFoto = { photos.takePhoto() },
                aoEscolherFoto = { photos.pickPhoto() },
                aoLocalizar = ::ondeEstou,
                aoProcurar = ::procurar,
            )
        }
    }

    private fun ondeEstou() = location.current(rationale = "A localização mostra a que distância você está do Gonzaga.") { r ->
        status = when (r) {
            is LocationResult.Found -> {
                val metros = r.point.distanceTo(gonzaga).toInt()
                NotifyKit.requestPermission(permissions) { ok ->
                    if (ok) NotifyKit.show(this, "Você está a $metros m do Gonzaga", "Toque para abrir o app")
                }
                "Você está a $metros m do Gonzaga" + if (r.point.precise) "" else " (aproximado)"
            }
            is LocationResult.PermissionDenied -> if (r.permanently) "Localização bloqueada: libere nas Configurações" else "Sem permissão de localização"
            LocationResult.Unavailable -> "Sem sinal de GPS"
        }
    }

    private fun procurar() {
        btStatus = "Procurando…"
        aparelhos.clear()
        bluetooth.scan(seconds = 5, rationale = "O Bluetooth acha a pulseira e a balança da academia.", onDevice = { aparelhos += it }) { r ->
            btStatus = when (r) {
                is BluetoothScanResult.Found -> {
                    aparelhos.clear(); aparelhos += r.devices   // lista final, do sinal mais forte para o mais fraco
                    "${r.devices.size} aparelho(s); mais perto: ${r.devices.firstOrNull()?.name ?: "nenhum"}"
                }
                is BluetoothScanResult.PermissionDenied -> if (r.permanently) "Bluetooth bloqueado: libere nas Configurações" else "Sem permissão de Bluetooth"
                BluetoothScanResult.BluetoothOff -> "O Bluetooth ficou desligado"
                BluetoothScanResult.Unsupported -> "Este aparelho não tem Bluetooth LE"
            }
        }
    }

    /** Sem biblioteca de imagens: lê a foto e reduz para caber no cartão. Num app real, Coil faz isso: AsyncImage(model = uri). */
    private fun carregar(uri: Uri): Bitmap? = contentResolver.openInputStream(uri)?.use { entrada ->
        BitmapFactory.decodeStream(entrada, null, BitmapFactory.Options().apply { inSampleSize = 2 })
    }
}
