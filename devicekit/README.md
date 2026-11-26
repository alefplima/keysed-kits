# DeviceKit

[![Maven Central](https://img.shields.io/maven-metadata/v.svg?metadataUrl=https%3A%2F%2Frepo1.maven.org%2Fmaven2%2Fbr%2Fcom%2Fkeysed%2Fdevicekit%2Fmaven-metadata.xml&label=maven-central)](https://central.sonatype.com/artifact/br.com.keysed/devicekit)

Câmera, galeria, permissões, localização, notificações, internet e Bluetooth no Android, sem o código repetitivo.
Cada recurso é **uma propriedade** na sua Activity (ou Fragment) e **uma chamada** no clique.

```kotlin
implementation("br.com.keysed:devicekit:1.1.0")
```

Requisitos: minSdk 24 e `mavenCentral()` (já vem nos projetos novos do Android Studio).

| Recurso | Classe | Permissão no Manifest |
|---|---|---|
| [Foto da câmera e da galeria](#1-foto-da-câmera-ou-da-galeria) | `PhotoKit` | **nenhuma** (não declare `CAMERA`) |
| [Permissões com explicação](#2-permissões-com-explicação) | `PermissionKit` | as que você pedir |
| [Onde o usuário está](#3-onde-o-usuário-está) | `LocationKit`, `GeoPoint` | `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION` |
| [Notificação](#4-notificação) | `NotifyKit` | `POST_NOTIFICATIONS` (Android 13+) |
| [Internet: tem ou não tem?](#5-internet-tem-ou-não-tem) *(1.1)* | `NetworkKit` | **nenhuma** (já vem na lib) |
| [Aparelhos Bluetooth por perto](#6-aparelhos-bluetooth-por-perto) *(1.1)* | `BluetoothKit` | ver a seção |

<p align="center"><img src="../docs/01_devicekit.png" width="420" alt="Cartão do app de exemplo: foto tirada pela câmera e a frase 'Você está a 311 m do Gonzaga'"></p>

> **XML ou Compose?** Tanto faz. As kits ficam na `Activity` (ou no `Fragment`) nos dois casos. Em Compose, a `Activity` guarda o resultado num `mutableStateOf` e passa para a tela. Veja o app [`exemplo-compose`](../exemplo-compose/src/main/java/br/com/keysed/kits/compose/MainActivity.kt).

> Imagem real gerada pelo teste do app de exemplo ([`VitrineTest`](../exemplo/src/test/java/br/com/keysed/kits/exemplo/VitrineTest.kt)): o teste faz o papel do app de câmera e do GPS.

---

## 1. Foto da câmera ou da galeria

**Caso de uso:** o usuário fotografa a capa de um produto ou escolhe uma foto já tirada, e o app mostra a imagem.

```kotlin
class MainActivity : AppCompatActivity() {

    // Crie como PROPRIEDADE: o Android exige registrar o pedido antes de a tela aparecer
    private val photos = PhotoKit(this, onCancel = { aviso.text = "Nenhuma foto" }) { uri ->
        imagem.setImageURI(uri)        // ou Coil: imagem.load(uri). Em Compose: foto = uri (um mutableStateOf)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ...
        btnCamera.setOnClickListener { photos.takePhoto() }    // abre o app de câmera
        btnGaleria.setOnClickListener { photos.pickPhoto() }   // abre o Photo Picker
    }
}
```

O que acontece:
- **`takePhoto()`**: o app de câmera grava a foto **inteira** (não a miniatura) em `PhotoKit.photosDir(context)`, uma pasta privada do app. Se o usuário desistir, o arquivo vazio é apagado e `onCancel` é chamado. Sem app de câmera no aparelho, também cai em `onCancel`.
- **`pickPhoto()`**: abre o Photo Picker do sistema. O app recebe **só** a foto escolhida, sem pedir acesso à galeria.
- **Manifest:** nada a declarar. A lib traz o próprio `FileProvider`, que o Gradle mescla no seu app (confira na aba *Merged Manifest* do Android Studio).

## 2. Permissões com explicação

**Caso de uso:** pedir uma permissão perigosa no momento certo, explicar o motivo quando o usuário já negou uma vez e mandá-lo às Configurações quando a negativa for definitiva.

```kotlin
private val permissions = PermissionKit(this)

fun pedirMicrofone() = permissions.request(Manifest.permission.RECORD_AUDIO, rationale = "Para gravar o áudio da aula.") { r ->
    when (r) {
        PermissionResult.Granted -> gravar()
        is PermissionResult.Partial -> usar(r.granted)                     // pediu várias, ganhou parte
        is PermissionResult.Denied -> if (r.permanently) PermissionKit.openAppSettings(this) else avisar()
    }
}
```

- Na **segunda** tentativa, depois de uma negativa, a lib mostra o texto de `rationale` antes do diálogo do sistema:

<p align="center"><img src="../docs/02_explicacao.png" width="300" alt="Diálogo da DeviceKit explicando por que o app precisa da localização, com os botões Agora não e Continuar"></p>

- Permissões que não existem na versão do aparelho são puladas e contam como concedidas. Exemplos: `BLUETOOTH_SCAN` num Android 11 e `POST_NOTIFICATIONS` num Android 12. Desde a 1.1, a lib conhece todas as permissões criadas a partir do Android 10.
- O diálogo do sistema mostra só as permissões que faltam, e o resultado fala de todas.
- `permanently = true` quer dizer que o Android **não vai mais mostrar** o diálogo (o usuário negou duas vezes). Só as Configurações resolvem.
- Esqueceu de declarar a permissão no Manifest? A lib lança um erro dizendo exatamente qual linha falta.

## 3. Onde o usuário está

**Caso de uso:** saber a que distância o usuário está de um ponto (loja, praia, ponto de entrega).

```kotlin
private val location = LocationKit(this)
private val loja = GeoPoint(-23.9681, -46.3333)

fun ondeEstou() = location.current(rationale = "Para mostrar a loja mais perto.") { r ->
    status.text = when (r) {
        is LocationResult.Found -> "Você está a ${r.point.distanceTo(loja).toInt()} m" + if (r.point.precise) "" else " (aproximado)"
        is LocationResult.PermissionDenied -> if (r.permanently) "Libere nas Configurações" else "Sem permissão"
        LocationResult.Unavailable -> "Sem sinal de GPS"
    }
}
```

- A lib pede **as duas** permissões (precisa e aproximada), como recomenda o Android 12+. Se o usuário escolher "Aproximada", `point.precise` vem `false` e `accuracyMeters` diz o tamanho da incerteza.
- A leitura usa o *Fused Location* do Google Play Services, já incluído como dependência.

Saída real do teste: `Localização: "Você está a 311 m do Gonzaga"`.

## 4. Notificação

**Caso de uso:** avisar o usuário que algo terminou (check-in feito, download pronto).

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    NotifyKit.channel(this, "pedidos", "Pedidos", description = "Quando o pedido fica pronto")   // opcional
}

fun avisar() = NotifyKit.requestPermission(permissions) { allowed ->     // só pergunta no Android 13+
    val id = NotifyKit.show(this, "Pedido pronto", "Retire no balcão 3", channelId = "pedidos", open = MainActivity::class.java)
    if (id == null) { /* sem permissão: siga sem notificação */ }
}
```

- `show` devolve o id da notificação, ou `null` se não pôde notificar. O app nunca quebra por falta de permissão.
- Sem `channelId`, a lib cria um canal padrão. O toque abre `open` (padrão: a tela inicial do app).

## 5. Internet: tem ou não tem?

**Caso de uso:** mostrar uma faixa "Sem internet", desabilitar o botão "Enviar" ou deixar o download grande para quando houver Wi-Fi.

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // ...
    NetworkKit.watch(this) { s ->              // agora e a cada mudança, só enquanto a tela está visível
        faixa.isVisible = !s.online
        btnBaixarVideos.isEnabled = s.online && !s.metered
    }
}

if (!NetworkKit.isOnline(this)) { /* uma consulta só, sem observar */ }
```

<p align="center"><img src="../docs/07_rede.png" width="420" alt="Cartão do app de exemplo: Online por Wi-Fi"></p>

- `online` só vale `true` quando **há internet de verdade**: o Android testou a conexão. Um Wi-Fi conectado mas sem internet (o de hotel antes do login, ou o roteador sem sinal da operadora) dá `false`.
- `type`: `WIFI`, `CELLULAR`, `ETHERNET`, `OTHER` ou `NONE`. `metered = true` quando a rede é tarifada (dados móveis, ou o celular de alguém servindo de roteador).
- `watch` para de observar quando a tela sai de vista e volta sozinho, sem gastar bateria em segundo plano. Num `Fragment`: `NetworkKit.watch(viewLifecycleOwner, requireContext()) { }`.
- Num ViewModel ou em Compose: `NetworkKit.observe(context)` devolve um `Flow<NetworkStatus>`. Em Compose:

```kotlin
val context = LocalContext.current
val rede by remember { NetworkKit.observe(context) }.collectAsStateWithLifecycle(NetworkKit.status(context))
if (!rede.online) Text("Sem internet")
```

Saída real do teste ([`DeviceKit11Test`](../exemplo/src/test/java/br/com/keysed/kits/exemplo/DeviceKit11Test.kt)), com a rede mudando enquanto a tela está aberta:

```
Ao abrir: NetworkStatus(online=true, type=WIFI, metered=false) → "✓ Online por Wi-Fi"
Wi-Fi do hotel, sem login → "✗ Conectado, mas sem internet"
Saiu do hotel, 4G → "✓ Online por dados móveis (tarifada)"
Túnel → "✗ Sem internet"
Tela em segundo plano: 0 callback(s) (não gasta bateria)
```

## 6. Aparelhos Bluetooth por perto

**Caso de uso:** achar a pulseira, a balança ou o sensor de um projeto (ESP32, por exemplo) antes de conectar. A `BluetoothKit` cuida de tudo o que vem antes da busca: confere se o aparelho tem Bluetooth LE, pede as permissões certas para a versão do Android e pede para ligar o Bluetooth.

Declare no `AndroidManifest.xml` (as permissões mudaram no Android 12):

```xml
<!-- Android 12 ou mais novo -->
<uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<!-- Android 11 ou mais antigo -->
<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30" />
<!-- o app também instala em aparelhos sem Bluetooth LE -->
<uses-feature android:name="android.hardware.bluetooth_le" android:required="false" />
```

```kotlin
private val bluetooth = BluetoothKit(this)      // propriedade, como as outras kits

fun procurar() = bluetooth.scan(
    seconds = 5,
    rationale = "O Bluetooth acha a sua pulseira.",
    onDevice = { d -> lista.append("${d.name ?: "(sem nome)"}  ${d.rssi} dBm\n") },   // cada aparelho novo, na hora
) { r ->
    status.text = when (r) {
        is BluetoothScanResult.Found -> "${r.devices.size} aparelho(s); mais perto: ${r.devices.firstOrNull()?.name}"
        is BluetoothScanResult.PermissionDenied -> if (r.permanently) "Libere nas Configurações" else "Sem permissão"
        BluetoothScanResult.BluetoothOff -> "O Bluetooth ficou desligado"
        BluetoothScanResult.Unsupported -> "Este aparelho não tem Bluetooth LE"
    }
}
```

<p align="center"><img src="../docs/08_bluetooth.png" width="420" alt="Cartão do app de exemplo: 3 aparelhos encontrados, a Pulseira Fit com -48 dBm é a mais perto"></p>

- `Found.devices` vem do sinal mais forte para o mais fraco. `rssi` é a força em dBm: quanto mais perto de 0, mais perto o aparelho está.
- Com `neverForLocation`, o Android 12+ não pede localização para a busca. Sem essa marca, você promete à loja que não usa o Bluetooth para descobrir onde o usuário está.
- `bluetooth.stop()` encerra antes do tempo. Se a tela fechar no meio da busca, a lib desliga o rádio sozinha.
- A 1.1 **busca** aparelhos. Conectar e trocar dados (GATT) depende de cada aparelho e fica com o seu código, usando o `address` encontrado.

Saída real do teste, incluindo o Android 11 (`@Config(sdk = [30])`):

```
Android 37 pede: BLUETOOTH_SCAN, BLUETOOTH_CONNECT
Bluetooth desligado → abre: android.bluetooth.adapter.action.REQUEST_ENABLE
Depois de 5 s: "3 aparelho(s); mais perto: Pulseira"
Android 30 pede: ACCESS_FINE_LOCATION
Busca no Android 11: "3 aparelho(s); mais perto: Pulseira"
Usuário não quis ligar → "O Bluetooth ficou desligado"
Aparelho sem BLE → "Este aparelho não tem Bluetooth LE" (nenhum diálogo aberto: true)
```

---

## Testar sem emulador (Robolectric)

A lib expõe pontos trocáveis **só para testes**:

```kotlin
LocationKit.source = { _, precise -> GeoPoint(-23.9709, -46.3330, 8f, precise) }   // GPS falso
PhotoKit.uriFor = { _, arquivo -> Uri.fromFile(arquivo) }                         // Windows: ver abaixo
BluetoothKit.source = { _, onDevice -> onDevice(BleDevice("AA:BB:CC:DD:EE:01", "Pulseira", -48)); {} }   // aparelhos falsos
```

A rede não precisa de ponto trocável: o Robolectric já simula o `ConnectivityManager` (`ShadowNetworkCapabilities`).

O teste faz o papel do app de câmera assim (trecho de [`DeviceKitTest`](../exemplo/src/test/java/br/com/keysed/kits/exemplo/DeviceKitTest.kt)):

```kotlin
a.btnFoto.performClick()
val pedido = shadowOf(a).nextStartedActivityForResult.intent              // android.media.action.IMAGE_CAPTURE
val destino = IntentCompat.getParcelableExtra(pedido, MediaStore.EXTRA_OUTPUT, Uri::class.java)!!
File(destino.path!!).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
shadowOf(a).receiveResult(pedido, Activity.RESULT_OK, null)               // "Foto pronta"
```

## Problemas comuns

| Sintoma | Causa e solução |
|---|---|
| `IllegalStateException: ... attempting to register while current state is RESUMED` | A kit foi criada dentro do clique. Crie `PhotoKit`, `PermissionKit` e `LocationKit` como **propriedades** da Activity/Fragment. |
| `SecurityException` ao abrir a câmera | O app declara `CAMERA` e o usuário não concedeu. Remova `CAMERA` do Manifest: a `PhotoKit` não precisa dela. |
| Erro dizendo que falta `<uses-permission ...>` | Declare no Manifest as permissões do recurso (tabela no topo). |
| `Failed to find configured root` em teste no Windows | O `FileProvider` do Robolectric não entende `\` nos caminhos. Use `PhotoKit.uriFor = { _, f -> Uri.fromFile(f) }` no teste. |
| A permissão volta negada sem o diálogo aparecer, em teste | O teste respondeu com `onRequestPermissionsResult` direto, e o Android ainda acha que o pedido anterior está aberto. Veja o `responder` em [`DeviceKit11Test`](../exemplo/src/test/java/br/com/keysed/kits/exemplo/DeviceKit11Test.kt). |
| A busca Bluetooth não acha nada | Bluetooth LE não funciona no emulador. Teste num aparelho de verdade, perto de algo que anuncie (pulseira, fone, ESP32). |
| `NoSuchMethodException` (InputManager) em teste de tela | O `espresso-core` 3.5.x quebra na API 37. Adicione `testImplementation("androidx.test.espresso:espresso-core:3.7.0")`. |

## Usada em

Apps reais das aulas de Programação para Dispositivos Móveis: a Gibiteca (câmera e galeria com `PhotoKit`) e o Check-in na Praia (`LocationKit`, `PermissionKit`, `NotifyKit`).

<p align="center">
  <img src="../docs/apps/gibiteca.png" width="260" alt="App Gibiteca: coleção de gibis com fotos de capa">
  <img src="../docs/apps/checkin.png" width="260" alt="App Check-in na Praia: Check-in no Gonzaga, a 60 m do ponto da praia">
</p>

## Licença

Apache License 2.0. © 2026 Alessandro Lima · [Keysed](https://keysed.com.br/). Código-fonte: [alefplima/keysed-kits](https://github.com/alefplima/keysed-kits).
