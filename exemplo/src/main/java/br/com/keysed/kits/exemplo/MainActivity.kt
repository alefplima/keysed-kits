package br.com.keysed.kits.exemplo

import android.os.Bundle
import android.view.View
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
import br.com.keysed.kits.exemplo.databinding.ActivityMainBinding
import br.com.keysed.utilkit.Cep
import br.com.keysed.utilkit.Cpf
import br.com.keysed.utilkit.Mask
import br.com.keysed.utilkit.Money
import br.com.keysed.utilkit.Pix
import br.com.keysed.utilkit.mask
import br.com.keysed.utilkit.sum

/** App de exemplo: a tela está em res/layout/activity_main.xml; aqui só ligamos os botões às kits. */
class MainActivity : AppCompatActivity() {

    lateinit var binding: ActivityMainBinding

    // DeviceKit: cada recurso numa linha, criado como PROPRIEDADE (antes de a tela aparecer)
    private val photos = PhotoKit(this, onCancel = { binding.status.text = "Nenhuma foto" }) { uri ->
        binding.foto.setImageURI(uri)
        binding.status.text = "Foto pronta"
    }
    private val permissions = PermissionKit(this)
    private val location = LocationKit(this)
    private val bluetooth = BluetoothKit(this)

    private val gonzaga = GeoPoint(-23.9681, -46.3333)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // DeviceKit: foto e localização
        binding.btnFoto.setOnClickListener { photos.takePhoto() }
        binding.btnGaleria.setOnClickListener { photos.pickPhoto() }
        binding.btnLocal.setOnClickListener { ondeEstou() }

        // DeviceKit 1.1: internet (só observa enquanto a tela está visível) e Bluetooth
        NetworkKit.watch(this) { s -> binding.rede.text = descrever(s.online, s.type, s.metered) }
        binding.btnBluetooth.setOnClickListener { procurar() }

        // UtilKit: máscara enquanto digita e validação
        binding.cpf.mask(Mask.CPF)
        binding.cep.mask(Mask.CEP)
        binding.cpf.doAfterTextChanged { conferir() }
        binding.cep.doAfterTextChanged { conferir() }

        // UtilKit: dinheiro em centavos
        val itens = listOf(Money.reais(12, 50), Money.parse("R$ 3,00")!!, Money.parse("0,10")!!, Money.parse("0,20")!!)
        binding.total.text = "Itens: " + itens.joinToString(" + ") { it.format() } +
            "\nTotal: " + itens.sum().format() + "   (em Double: ${12.5 + 3.0 + 0.1 + 0.2})" +
            "\nDividido por 3: " + itens.sum().split(3).joinToString(" + ") { it.format() } +
            "\nGorjeta de 10%: " + itens.sum().percent(10).format()

        // UtilKit: Pix
        binding.btnPix.setOnClickListener {
            val code = Pix.payload(key = "+5513991234567", name = "Quiosque do Ze", city = "Santos", amount = Money.parse("25,90"))
            binding.qr.setImageBitmap(Pix.qrCode(code, 400))
            binding.qr.visibility = View.VISIBLE
            binding.pixCode.text = code
        }
    }

    private fun ondeEstou() = location.current(rationale = "A localização mostra a que distância você está do Gonzaga.") { r ->
        binding.status.text = when (r) {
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
        binding.btStatus.text = "Procurando…"
        binding.btLista.text = ""
        bluetooth.scan(
            seconds = 5,
            rationale = "O Bluetooth acha a pulseira e a balança da academia.",
            onDevice = { d -> binding.btLista.append("${d.name ?: "(sem nome)"}  ${d.rssi} dBm\n") },
        ) { r ->
            binding.btStatus.text = when (r) {
                is BluetoothScanResult.Found -> "${r.devices.size} aparelho(s); mais perto: ${r.devices.firstOrNull()?.name ?: "nenhum"}"
                is BluetoothScanResult.PermissionDenied -> if (r.permanently) "Bluetooth bloqueado: libere nas Configurações" else "Sem permissão de Bluetooth"
                BluetoothScanResult.BluetoothOff -> "O Bluetooth ficou desligado"
                BluetoothScanResult.Unsupported -> "Este aparelho não tem Bluetooth LE"
            }
        }
    }

    private fun conferir() {
        val cpf = binding.cpf.text
        val cep = binding.cep.text
        binding.docStatus.text = listOfNotNull(
            cpf.takeIf { it.length == 14 }?.let { if (Cpf.isValid(it.toString())) "✓ CPF válido" else "✗ CPF inválido" },
            cep.takeIf { it.length == 9 }?.let { if (Cep.isValid(it.toString())) "✓ CEP válido" else "✗ CEP inválido" },
        ).joinToString("  ·  ")
    }

    private fun descrever(online: Boolean, tipo: NetworkType, tarifada: Boolean): String = when {
        !online && tipo == NetworkType.NONE -> "✗ Sem internet"
        !online -> "✗ Conectado, mas sem internet"
        else -> "✓ Online por " + when (tipo) {
            NetworkType.WIFI -> "Wi-Fi"
            NetworkType.CELLULAR -> "dados móveis"
            NetworkType.ETHERNET -> "cabo"
            else -> "outra rede"
        } + if (tarifada) " (tarifada)" else ""
    }
}
