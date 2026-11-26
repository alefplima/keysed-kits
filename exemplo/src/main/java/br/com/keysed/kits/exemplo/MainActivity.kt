package br.com.keysed.kits.exemplo

import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import br.com.keysed.devicekit.BluetoothKit
import br.com.keysed.devicekit.BluetoothScanResult
import br.com.keysed.devicekit.GeoPoint
import br.com.keysed.devicekit.LocationKit
import br.com.keysed.devicekit.LocationResult
import br.com.keysed.devicekit.NetworkKit
import br.com.keysed.devicekit.NetworkType
import br.com.keysed.devicekit.NotifyKit
import br.com.keysed.devicekit.PermissionKit
import br.com.keysed.devicekit.PhotoKit
import br.com.keysed.utilkit.Cep
import br.com.keysed.utilkit.Cpf
import br.com.keysed.utilkit.Mask
import br.com.keysed.utilkit.Money
import br.com.keysed.utilkit.Pix
import br.com.keysed.utilkit.mask
import br.com.keysed.utilkit.sum
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

/** App de exemplo: um cartão por recurso das duas libs. */
class MainActivity : AppCompatActivity() {

    lateinit var foto: ImageView
    lateinit var status: TextView
    lateinit var cpf: EditText
    lateinit var cep: EditText
    lateinit var docStatus: TextView
    lateinit var total: TextView
    lateinit var qr: ImageView
    lateinit var pixCode: TextView
    lateinit var btnFoto: MaterialButton
    lateinit var btnGaleria: MaterialButton
    lateinit var btnLocal: MaterialButton
    lateinit var btnPix: MaterialButton
    lateinit var rede: TextView
    lateinit var btStatus: TextView
    lateinit var btLista: TextView
    lateinit var btnBluetooth: MaterialButton

    // DeviceKit: cada recurso numa linha, criado como propriedade (antes de a tela aparecer)
    private val photos = PhotoKit(this, onCancel = { status.text = "Nenhuma foto" }) { uri -> foto.setImageURI(uri); status.text = "Foto pronta" }
    private val permissions = PermissionKit(this)
    private val location = LocationKit(this)
    private val bluetooth = BluetoothKit(this)

    private val gonzaga = GeoPoint(-23.9681, -46.3333)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        foto = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(dp(140), dp(140)); scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(0xFFE8E0F0.toInt()) }
        status = texto("Toque em um botão para começar")
        btnFoto = botao("Câmera") { photos.takePhoto() }
        btnGaleria = botao("Galeria") { photos.pickPhoto() }
        btnLocal = botao("Onde estou?") { ondeEstou() }

        // DeviceKit 1.1: rede e Bluetooth
        rede = texto("…")
        NetworkKit.watch(this) { s ->
            rede.text = if (!s.online) (if (s.type == NetworkType.NONE) "✗ Sem internet" else "✗ Conectado, mas sem internet") else "✓ Online por " + when (s.type) {
                NetworkType.WIFI -> "Wi-Fi"; NetworkType.CELLULAR -> "dados móveis"; NetworkType.ETHERNET -> "cabo"; else -> "outra rede"
            } + if (s.metered) " (tarifada)" else ""
        }
        btStatus = texto("")
        btLista = texto("").apply { typeface = Typeface.MONOSPACE; setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f) }
        btnBluetooth = botao("Procurar aparelhos") { procurar() }

        // UtilKit: máscara enquanto digita. TYPE_CLASS_PHONE abre o teclado numérico E aceita '.', '-' e '/' da máscara
        cpf = campo("CPF").apply { mask(Mask.CPF) }
        cep = campo("CEP").apply { mask(Mask.CEP) }
        docStatus = texto("")
        val conferir = {
            docStatus.text = listOfNotNull(
                cpf.text.takeIf { it.length == 14 }?.let { if (Cpf.isValid(it.toString())) "✓ CPF válido" else "✗ CPF inválido" },
                cep.text.takeIf { it.length == 9 }?.let { if (Cep.isValid(it.toString())) "✓ CEP válido" else "✗ CEP inválido" },
            ).joinToString("  ·  ")
        }
        cpf.doAfterTextChanged { conferir() }
        cep.doAfterTextChanged { conferir() }

        val itens = listOf(Money.reais(12, 50), Money.parse("R$ 3,00")!!, Money.parse("0,10")!!, Money.parse("0,20")!!)
        total = texto(
            "Itens: " + itens.joinToString(" + ") { it.format() } +
                "\nTotal: " + itens.sum().format() + "   (em Double: ${12.5 + 3.0 + 0.1 + 0.2})" +
                "\nDividido por 3: " + itens.sum().split(3).joinToString(" + ") { it.format() } +
                "\nGorjeta de 10%: " + itens.sum().percent(10).format()
        )

        qr = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(dp(150), dp(150)); visibility = View.GONE }
        pixCode = texto("").apply { setTextIsSelectable(true); typeface = Typeface.MONOSPACE; setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f) }
        btnPix = botao("Gerar Pix de R$ 25,90") {
            val code = Pix.payload(key = "+5513991234567", name = "Quiosque do Ze", city = "Santos", amount = Money.parse("25,90"))
            qr.setImageBitmap(Pix.qrCode(code, 400)); qr.visibility = View.VISIBLE; pixCode.text = code
        }

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(32), dp(16), dp(24))
            addView(TextView(context).apply { text = "Keysed Kits"; setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f); typeface = Typeface.DEFAULT_BOLD })
            addView(texto("DeviceKit + UtilKit · app de exemplo"))
            addView(cartao("DeviceKit · foto e localização", linha(foto), linha(btnFoto, btnGaleria, btnLocal), status))
            addView(cartao("DeviceKit · internet", rede))
            addView(cartao("DeviceKit · Bluetooth", linha(btnBluetooth), btStatus, btLista))
            addView(cartao("UtilKit · máscaras e validação", cpf, cep, docStatus))
            addView(cartao("UtilKit · dinheiro em centavos", total))
            addView(cartao("UtilKit · Pix copia e cola", linha(btnPix), linha(qr), pixCode))
        }
        setContentView(ScrollView(this).apply { addView(raiz) })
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

    private fun procurar() {
        btStatus.text = "Procurando…"; btLista.text = ""
        bluetooth.scan(seconds = 5, rationale = "O Bluetooth acha a pulseira e a balança da academia.",
            onDevice = { d -> btLista.append("${d.name ?: "(sem nome)"}  ${d.rssi} dBm\n") }) { r ->
            btStatus.text = when (r) {
                is BluetoothScanResult.Found -> "${r.devices.size} aparelho(s); mais perto: ${r.devices.firstOrNull()?.name ?: "nenhum"}"
                is BluetoothScanResult.PermissionDenied -> if (r.permanently) "Bluetooth bloqueado: libere nas Configurações" else "Sem permissão de Bluetooth"
                BluetoothScanResult.BluetoothOff -> "O Bluetooth ficou desligado"
                BluetoothScanResult.Unsupported -> "Este aparelho não tem Bluetooth LE"
            }
        }
    }

    // --- montagem da tela (só layout) ---
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun texto(t: String) = TextView(this).apply { text = t; setPadding(0, dp(4), 0, dp(4)) }
    private fun campo(h: String) = EditText(this).apply { hint = h; inputType = InputType.TYPE_CLASS_PHONE }
    private fun botao(t: String, acao: () -> Unit) = MaterialButton(this).apply { text = t; setOnClickListener { acao() } }
    private fun linha(vararg vs: View) = LinearLayout(this).apply {
        gravity = Gravity.CENTER
        vs.forEach { v -> addView(v); (v.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }
    }
    private fun cartao(titulo: String, vararg vs: View) = MaterialCardView(this).apply {
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(12))
            addView(TextView(context).apply { text = titulo; typeface = Typeface.DEFAULT_BOLD; setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f) })
            vs.forEach(::addView)
        })
    }
}
