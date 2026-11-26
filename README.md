# Keysed Kits

[![DeviceKit no Maven Central](https://img.shields.io/maven-metadata/v.svg?metadataUrl=https%3A%2F%2Frepo1.maven.org%2Fmaven2%2Fbr%2Fcom%2Fkeysed%2Fdevicekit%2Fmaven-metadata.xml&label=devicekit)](https://central.sonatype.com/artifact/br.com.keysed/devicekit)
[![UtilKit no Maven Central](https://img.shields.io/maven-metadata/v.svg?metadataUrl=https%3A%2F%2Frepo1.maven.org%2Fmaven2%2Fbr%2Fcom%2Fkeysed%2Futilkit%2Fmaven-metadata.xml&label=utilkit)](https://central.sonatype.com/artifact/br.com.keysed/utilkit)
[![Licença Apache 2.0](https://img.shields.io/badge/licen%C3%A7a-Apache%202.0-blue)](LICENSE)

Duas bibliotecas Android, em Kotlin, que tiram o código repetitivo dos apps do dia a dia:

| Lib | Instalação | O que faz |
|---|---|---|
| **[DeviceKit](devicekit/README.md)** | `implementation("br.com.keysed:devicekit:1.1.0")` | Câmera e galeria, permissões, localização, notificações, internet e Bluetooth |
| **[UtilKit](utilkit/README.md)** | `implementation("br.com.keysed:utilkit:1.0.0")` | CPF, CNPJ (inclusive alfanumérico), telefone e CEP com máscaras; dinheiro e datas pt-BR; consulta de CEP; Pix copia e cola + QR |

Requisitos: minSdk 24 e `mavenCentral()` (já vem nos projetos novos do Android Studio).

**Documentação completa, com caso de uso, código, imagem e problemas comuns de cada recurso:** [DeviceKit](devicekit/README.md) · [UtilKit](utilkit/README.md).

### O mesmo app em XML e em Compose

As libs não dependem de nenhum dos dois: funcionam com layout XML e com Jetpack Compose. O repositório traz o mesmo app de exemplo feito dos dois jeitos:

| Layout XML + ViewBinding (módulo `exemplo`) | Jetpack Compose (módulo `exemplo-compose`) |
|---|---|
| <img src="docs/06_app_completo.png" width="330" alt="App de exemplo em layout XML"> | <img src="docs/compose_01_app_completo.png" width="330" alt="O mesmo app em Jetpack Compose"> |
| [`activity_main.xml`](exemplo/src/main/res/layout/activity_main.xml) · [`MainActivity.kt`](exemplo/src/main/java/br/com/keysed/kits/exemplo/MainActivity.kt) | [`Tela.kt`](exemplo-compose/src/main/java/br/com/keysed/kits/compose/Tela.kt) · [`MainActivity.kt`](exemplo-compose/src/main/java/br/com/keysed/kits/compose/MainActivity.kt) |

O que muda em Compose:
- **Nada nas kits de câmera, permissão, localização e Bluetooth.** Elas continuam sendo propriedades da `Activity`, porque o Android exige registrar esses pedidos antes de a tela aparecer. A `Activity` guarda o resultado em `mutableStateOf`, e a tela redesenha sozinha.
- **Internet:** `NetworkKit.observe(context).collectAsStateWithLifecycle(...)` em vez de `NetworkKit.watch`.
- **Máscara:** `Mask.CPF.apply(texto)` dentro do `onValueChange`, em vez de `editText.mask(Mask.CPF)`.

As imagens foram geradas pelos testes dos dois apps, sem emulador:

```
./gradlew :exemplo:testDebugUnitTest :exemplo-compose:testDebugUnitTest -Proborazzi.test.record=true   # atualiza docs/*.png
```

## DeviceKit em 30 segundos

```kotlin
class MainActivity : AppCompatActivity() {
    // crie como propriedades (antes de a tela aparecer)
    private val photos = PhotoKit(this, onCancel = { }) { uri -> image.load(uri) }
    private val permissions = PermissionKit(this)
    private val location = LocationKit(this)

    fun exemplos() {
        photos.takePhoto()            // foto inteira, sem permissão nenhuma
        photos.pickPhoto()            // Photo Picker: só a foto escolhida

        location.current(rationale = "Para achar a praia mais perto") { r ->
            when (r) {
                is LocationResult.Found -> r.point.distanceTo(GeoPoint(-23.96, -46.33))
                is LocationResult.PermissionDenied -> if (r.permanently) PermissionKit.openAppSettings(this)
                LocationResult.Unavailable -> { /* sem sinal */ }
            }
        }

        NotifyKit.requestPermission(permissions) { allowed ->
            if (allowed) NotifyKit.show(this, "Check-in feito", "Você está no Gonzaga")
        }

        NetworkKit.watch(this) { s -> faixa.isVisible = !s.online }          // 1.1: internet de verdade, Wi-Fi ou dados

        bluetooth.scan(seconds = 5) { r ->                                   // 1.1: private val bluetooth = BluetoothKit(this)
            if (r is BluetoothScanResult.Found) r.devices.firstOrNull()?.name
        }
    }
}
```

- **Câmera:** não precisa de permissão nem de provider no Manifest, porque a lib traz o dela. **Não declare `CAMERA`**: declarada e não concedida, a câmera lança `SecurityException`.
- **Permissões:** são pedidas com explicação, e o resultado distingue concedida, parcial e negada (inclusive a negativa *definitiva*). Declare no seu Manifest só as que usar: `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION` para localização, `POST_NOTIFICATIONS` para notificação. Esquecer de declarar gera um erro claro dizendo a linha que falta.
- **Testes (Robolectric):**
  - `LocationKit.source = { _, _ -> GeoPoint(...) }` simula o GPS.
  - No Windows, `PhotoKit.uriFor = { _, f -> Uri.fromFile(f) }`.

## UtilKit em 30 segundos

```kotlin
Cpf.isValid("529.982.247-25")            // true
Cnpj.isValid("12.ABC.345/01DE-35")       // true (CNPJ alfanumérico)
Phone.format("13991234567")              // "(13) 99123-4567"
cpfEditText.mask(Mask.CPF)               // máscara enquanto digita (Compose: Mask.CPF.apply(texto))

val total = listOf(Money.reais(12, 50), Money.parse("R$ 3,00")!!).sum()   // centavos em Long, sem erro de Double
total.format()                           // "R$ 15,50"
Money(10000).split(3)                    // R$ 33,34 + 33,33 + 33,33

BrDates.formatDate(millis)               // "26/11/2026"
BrDates.relative(millis)                 // "ontem", "há 3 dias"

when (val r = CepLookup().lookup("11015-000")) {   // ViaCEP; se cair, BrasilAPI
    is CepResult.Found -> r.address.city            // "Santos"
    else -> { }
}

val code = Pix.payload(key = "+5513991234567", name = "Quiosque do Ze", city = "Santos", amount = Money.parse("25,90"))
imageView.setImageBitmap(Pix.qrCode(code))
```

O código Pix segue o *Manual de Padrões para Iniciação do Pix* do Banco Central (v2.10.0). O teste confere o exemplo oficial do manual, caractere por caractere. É um QR **estático**: para saber se a cobrança foi paga, o recebedor consulta o próprio banco.

## Versões

O que mudou em cada versão: [CHANGELOG.md](CHANGELOG.md).


Cada biblioteca tem a própria versão, e as tags levam o nome dela: `devicekit-v1.0.0`, `utilkit-v1.0.0`. Correções sobem o último número (1.0.1); novidades que não quebram código sobem o do meio (1.1.0).

## Licença

Apache License 2.0. © 2026 Alessandro Lima · [Keysed](https://keysed.com.br/).
