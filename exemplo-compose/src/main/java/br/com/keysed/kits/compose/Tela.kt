package br.com.keysed.kits.compose

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.keysed.devicekit.BleDevice
import br.com.keysed.devicekit.NetworkKit
import br.com.keysed.devicekit.NetworkStatus
import br.com.keysed.devicekit.NetworkType
import br.com.keysed.utilkit.Cep
import br.com.keysed.utilkit.Cpf
import br.com.keysed.utilkit.Mask
import br.com.keysed.utilkit.Money
import br.com.keysed.utilkit.Pix
import br.com.keysed.utilkit.sum

/** A tela inteira. Recebe o estado e as ações da Activity; não conhece as kits de câmera, GPS e Bluetooth. */
@Composable
fun Tela(
    foto: Bitmap?,
    status: String,
    btStatus: String,
    aparelhos: List<BleDevice>,
    aoTirarFoto: () -> Unit,
    aoEscolherFoto: () -> Unit,
    aoLocalizar: () -> Unit,
    aoProcurar: () -> Unit,
    rede: NetworkStatus = redeAtual(),
) = MaterialTheme {
    Surface {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text("Keysed Kits", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("DeviceKit + UtilKit · app de exemplo em Compose")
            }

            Cartao("DeviceKit · foto e localização", "cartao_foto") {
                Box(Modifier.align(Alignment.CenterHorizontally).size(140.dp).background(Color(0xFFE8E0F0))) {
                    foto?.let { Image(it.asImageBitmap(), "Foto tirada ou escolhida", Modifier.size(140.dp), contentScale = ContentScale.Crop) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    Button(aoTirarFoto) { Text("Câmera") }
                    Button(aoEscolherFoto) { Text("Galeria") }
                    Button(aoLocalizar) { Text("Onde estou?") }
                }
                Text(status)
            }

            Cartao("DeviceKit · internet", "cartao_rede") { Text(descrever(rede)) }

            Cartao("DeviceKit · Bluetooth", "cartao_bluetooth") {
                Button(aoProcurar, Modifier.align(Alignment.CenterHorizontally)) { Text("Procurar aparelhos") }
                if (btStatus.isNotEmpty()) Text(btStatus)
                aparelhos.forEach { d -> Text("${d.name ?: "(sem nome)"}  ${d.rssi} dBm", fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 14.sp) }
            }

            Mascaras()
            Dinheiro()
            PixCopiaECola()
        }
    }
}

/** NetworkKit.observe é um Flow: em Compose, vira estado com collectAsStateWithLifecycle (para quando a tela sai de vista). */
@Composable
private fun redeAtual(): NetworkStatus {
    val context = LocalContext.current
    val fluxo = remember { NetworkKit.observe(context) }
    val rede by fluxo.collectAsStateWithLifecycle(NetworkKit.status(context))
    return rede
}

private fun descrever(s: NetworkStatus): String = when {
    !s.online && s.type == NetworkType.NONE -> "✗ Sem internet"
    !s.online -> "✗ Conectado, mas sem internet"
    else -> "✓ Online por " + when (s.type) {
        NetworkType.WIFI -> "Wi-Fi"
        NetworkType.CELLULAR -> "dados móveis"
        NetworkType.ETHERNET -> "cabo"
        else -> "outra rede"
    } + if (s.metered) " (tarifada)" else ""
}

/** Em Compose a máscara é aplicada no onValueChange: Mask.CPF.apply(texto). O cursor vai para o fim. */
@Composable
private fun Mascaras() = Cartao("UtilKit · máscaras e validação", "cartao_mascaras") {
    var cpf by remember { mutableStateOf(TextFieldValue("")) }
    var cep by remember { mutableStateOf(TextFieldValue("")) }
    fun mascarar(mask: Mask, v: TextFieldValue) = mask.apply(v.text).let { TextFieldValue(it, TextRange(it.length)) }

    OutlinedTextField(cpf, { cpf = mascarar(Mask.CPF, it) }, Modifier.fillMaxWidth().testTag("cpf"),
        label = { Text("CPF") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
    OutlinedTextField(cep, { cep = mascarar(Mask.CEP, it) }, Modifier.fillMaxWidth().testTag("cep"),
        label = { Text("CEP") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
    val avisos = listOfNotNull(
        cpf.text.takeIf { it.length == 14 }?.let { if (Cpf.isValid(it)) "✓ CPF válido" else "✗ CPF inválido" },
        cep.text.takeIf { it.length == 9 }?.let { if (Cep.isValid(it)) "✓ CEP válido" else "✗ CEP inválido" },
    )
    if (avisos.isNotEmpty()) Text(avisos.joinToString("  ·  "))
}

@Composable
private fun Dinheiro() = Cartao("UtilKit · dinheiro em centavos", "cartao_dinheiro") {
    val itens = listOf(Money.reais(12, 50), Money.parse("R$ 3,00")!!, Money.parse("0,10")!!, Money.parse("0,20")!!)
    Text("Itens: " + itens.joinToString(" + ") { it.format() })
    Text("Total: " + itens.sum().format() + "   (em Double: ${12.5 + 3.0 + 0.1 + 0.2})")
    Text("Dividido por 3: " + itens.sum().split(3).joinToString(" + ") { it.format() })
    Text("Gorjeta de 10%: " + itens.sum().percent(10).format())
}

@Composable
private fun PixCopiaECola() = Cartao("UtilKit · Pix copia e cola", "cartao_pix") {
    var codigo by rememberSaveable { mutableStateOf<String?>(null) }
    Button({ codigo = Pix.payload(key = "+5513991234567", name = "Quiosque do Ze", city = "Santos", amount = Money.parse("25,90")) },
        Modifier.align(Alignment.CenterHorizontally)) { Text("Gerar Pix de R$ 25,90") }
    codigo?.let { c ->
        val qr = remember(c) { Pix.qrCode(c, 400).asImageBitmap() }
        Image(qr, "QR Code do Pix", Modifier.align(Alignment.CenterHorizontally).size(150.dp))
        SelectionContainer { Text(c, fontFamily = FontFamily.Monospace, fontSize = 9.sp, lineHeight = 12.sp) }
    }
}

@Composable
private fun Cartao(titulo: String, tag: String, conteudo: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    OutlinedCard(Modifier.fillMaxWidth().testTag(tag)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titulo, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            conteudo()
        }
    }

@Preview(showBackground = true, heightDp = 1500)
@Composable
private fun TelaPreview() = Tela(
    foto = null, status = "Toque em um botão para começar", btStatus = "2 aparelho(s); mais perto: Pulseira",
    aparelhos = listOf(BleDevice("AA:BB:CC:DD:EE:01", "Pulseira", -48), BleDevice("AA:BB:CC:DD:EE:02", "Balança", -71)),
    aoTirarFoto = {}, aoEscolherFoto = {}, aoLocalizar = {}, aoProcurar = {},
    rede = NetworkStatus(online = true, type = NetworkType.WIFI, metered = false),
)
