# DeviceKit

[![Maven Central](https://img.shields.io/maven-metadata/v.svg?metadataUrl=https%3A%2F%2Frepo1.maven.org%2Fmaven2%2Fbr%2Fcom%2Fkeysed%2Fdevicekit%2Fmaven-metadata.xml&label=maven-central)](https://central.sonatype.com/artifact/br.com.keysed/devicekit)

Câmera, galeria, permissões, localização e notificações no Android, sem o código repetitivo.
Cada recurso é **uma propriedade** na sua Activity (ou Fragment) e **uma chamada** no clique.

```kotlin
implementation("br.com.keysed:devicekit:1.0.0")
```

Requisitos: minSdk 24 e `mavenCentral()` (já vem nos projetos novos do Android Studio).

| Recurso | Classe | Permissão no Manifest |
|---|---|---|
| [Foto da câmera e da galeria](#1-foto-da-câmera-ou-da-galeria) | `PhotoKit` | **nenhuma** (não declare `CAMERA`) |
| [Permissões com explicação](#2-permissões-com-explicação) | `PermissionKit` | as que você pedir |
| [Onde o usuário está](#3-onde-o-usuário-está) | `LocationKit`, `GeoPoint` | `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION` |
| [Notificação](#4-notificação) | `NotifyKit` | `POST_NOTIFICATIONS` (Android 13+) |

<p align="center"><img src="../docs/01_devicekit.png" width="420" alt="Cartão do app de exemplo: foto tirada pela câmera e a frase 'Você está a 311 m do Gonzaga'"></p>

> Imagem real gerada pelo teste do app de exemplo ([`VitrineTest`](../exemplo/src/test/java/br/com/keysed/kits/exemplo/VitrineTest.kt)): o teste faz o papel do app de câmera e do GPS.

---

## 1. Foto da câmera ou da galeria

**Caso de uso:** o usuário fotografa a capa de um produto ou escolhe uma foto já tirada, e o app mostra a imagem.

```kotlin
class MainActivity : AppCompatActivity() {

    // Crie como PROPRIEDADE: o Android exige registrar o pedido antes de a tela aparecer
    private val photos = PhotoKit(this, onCancel = { aviso.text = "Nenhuma foto" }) { uri ->
        imagem.setImageURI(uri)        // ou Coil: imagem.load(uri)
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

---

## Testar sem emulador (Robolectric)

A lib expõe dois pontos trocáveis **só para testes**:

```kotlin
LocationKit.source = { _, precise -> GeoPoint(-23.9709, -46.3330, 8f, precise) }   // GPS falso
PhotoKit.uriFor = { _, arquivo -> Uri.fromFile(arquivo) }                         // Windows: ver abaixo
```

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
| `NoSuchMethodException` (InputManager) em teste de tela | O `espresso-core` 3.5.x quebra na API 37. Adicione `testImplementation("androidx.test.espresso:espresso-core:3.7.0")`. |

## Usada em

Apps reais das aulas de Programação para Dispositivos Móveis: a Gibiteca (câmera e galeria com `PhotoKit`) e o Check-in na Praia (`LocationKit`, `PermissionKit`, `NotifyKit`).

<p align="center">
  <img src="../docs/apps/gibiteca.png" width="260" alt="App Gibiteca: coleção de gibis com fotos de capa">
  <img src="../docs/apps/checkin.png" width="260" alt="App Check-in na Praia: Check-in no Gonzaga, a 60 m do ponto da praia">
</p>

## Licença

Apache License 2.0. © 2026 Alessandro Lima · [Keysed](https://keysed.com.br/). Código-fonte: [alefplima/keysed-kits](https://github.com/alefplima/keysed-kits).
