package br.com.keysed.kits.exemplo

import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import br.com.keysed.devicekit.GeoPoint
import br.com.keysed.devicekit.LocationKit
import br.com.keysed.devicekit.LocationResult
import br.com.keysed.devicekit.NotifyKit
import br.com.keysed.devicekit.PermissionKit
import br.com.keysed.devicekit.PhotoKit
import br.com.keysed.utilkit.Mask
import br.com.keysed.utilkit.Money
import br.com.keysed.utilkit.Pix
import br.com.keysed.utilkit.mask

class MainActivity : AppCompatActivity() {

    lateinit var foto: ImageView
    lateinit var status: TextView
    lateinit var cpf: EditText
    lateinit var btnFoto: Button
    lateinit var btnGaleria: Button
    lateinit var btnLocal: Button
    lateinit var btnPix: Button

    // DeviceKit: cada recurso numa linha
    private val photos = PhotoKit(this, onCancel = { status.text = "Nenhuma foto" }) { uri -> foto.setImageURI(uri); status.text = "Foto pronta" }
    private val permissions = PermissionKit(this)
    private val location = LocationKit(this)

    private val gonzaga = GeoPoint(-23.9681, -46.3333)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        foto = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(400, 400) }
        status = TextView(this).apply { text = "Keysed Kits"; gravity = Gravity.CENTER }
        cpf = EditText(this).apply { hint = "CPF"; mask(Mask.CPF) }   // UtilKit: máscara numa linha
        btnFoto = Button(this).apply { text = "Câmera"; setOnClickListener { photos.takePhoto() } }
        btnGaleria = Button(this).apply { text = "Galeria"; setOnClickListener { photos.pickPhoto() } }
        btnLocal = Button(this).apply { text = "Onde estou?"; setOnClickListener { ondeEstou() } }
        btnPix = Button(this).apply {
            text = "Pix R$ 25,90"
            setOnClickListener {
                val code = Pix.payload(key = "+5513991234567", name = "Quiosque do Ze", city = "Santos", amount = Money.parse("25,90"))
                foto.setImageBitmap(Pix.qrCode(code, 400)); status.text = code
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(48, 96, 48, 48)
            listOf(foto, status, cpf, btnFoto, btnGaleria, btnLocal, btnPix).forEach(::addView)
        })
    }

    private fun ondeEstou() = location.current(rationale = "A localização mostra a que distância você está do Gonzaga.") { r ->
        status.text = when (r) {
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
}
