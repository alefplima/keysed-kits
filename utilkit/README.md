# UtilKit

[![Maven Central](https://img.shields.io/maven-metadata/v.svg?metadataUrl=https%3A%2F%2Frepo1.maven.org%2Fmaven2%2Fbr%2Fcom%2Fkeysed%2Futilkit%2Fmaven-metadata.xml&label=maven-central)](https://central.sonatype.com/artifact/br.com.keysed/utilkit)

O que todo app brasileiro precisa e o Android não traz: **CPF, CNPJ, telefone e CEP** (máscara e validação), **dinheiro em reais sem erro de arredondamento**, **datas em pt-BR**, **consulta de CEP** e **Pix copia e cola com QR Code**.

```kotlin
implementation("br.com.keysed:utilkit:1.0.0")
```

Requisitos: minSdk 24. Sem permissões para declarar: a `INTERNET` da consulta de CEP já vem no Manifest da lib.

| Recurso | Classe |
|---|---|
| [Máscara enquanto digita e validação](#1-máscara-e-validação) | `Mask`, `EditText.mask`, `Cpf`, `Cnpj`, `Phone`, `Cep` |
| [Dinheiro em centavos](#2-dinheiro-em-centavos) | `Money`, `List<Money>.sum()` |
| [Consulta de CEP](#3-consulta-de-cep) | `CepLookup`, `CepResult`, `Address` |
| [Pix copia e cola + QR Code](#4-pix-copia-e-cola--qr-code) | `Pix` |
| [Datas em português](#5-datas-em-português) | `BrDates`, `LocalDate.toBr()` |

> Todas as imagens abaixo são reais: geradas pelo teste [`VitrineTest`](../exemplo/src/test/java/br/com/keysed/kits/exemplo/VitrineTest.kt) a partir do [app de exemplo](../exemplo/src/main/java/br/com/keysed/kits/exemplo/MainActivity.kt).

---

## 1. Máscara e validação

**Caso de uso:** um cadastro em que o usuário digita só números e o campo se formata sozinho; o app avisa se o documento é válido.

No layout XML, use `inputType="phone"`: abre o teclado numérico e aceita os `.`, `-` e `/` da máscara.

```xml
<EditText
    android:id="@+id/cpf"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:hint="CPF"
    android:inputType="phone" />
```

```kotlin
binding.cpf.mask(Mask.CPF)   // com ViewBinding; sem ele: findViewById<EditText>(R.id.cpf).mask(Mask.CPF)
cpf.mask(Mask.CPF)        // 52998224725 → 529.982.247-25
cep.mask(Mask.CEP)        // 11015000    → 11015-000
fone.mask(Mask.PHONE)     // escolhe (##) ####-#### ou (##) #####-#### pelo tamanho

cpf.doAfterTextChanged { t ->
    aviso.text = if (Cpf.isValid(t.toString())) "✓ CPF válido" else "✗ CPF inválido"
}
```

<p align="center"><img src="../docs/03_mascaras.png" width="420" alt="Campos CPF 529.982.247-25 e CEP 11015-000 formatados, com o aviso CPF válido e CEP válido"></p>

Saída real do teste: `CPF digitado 52998224725 → 529.982.247-25 · ✓ CPF válido` e `CEP digitado 11015000 → 11015-000`.

Em **Jetpack Compose**, aplique a máscara no `onValueChange` (trecho do [`exemplo-compose`](../exemplo-compose/src/main/java/br/com/keysed/kits/compose/Tela.kt)):

```kotlin
var cpf by remember { mutableStateOf(TextFieldValue("")) }

OutlinedTextField(
    value = cpf,
    onValueChange = { v -> val m = Mask.CPF.apply(v.text); cpf = TextFieldValue(m, TextRange(m.length)) },   // cursor no fim
    label = { Text("CPF") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
)
if (cpf.text.length == 14) Text(if (Cpf.isValid(cpf.text)) "✓ CPF válido" else "✗ CPF inválido")
```

<p align="center"><img src="../docs/compose_02_mascaras.png" width="420" alt="Campos CPF e CEP em Compose, já formatados, com CPF válido e CEP válido"></p>

Sem tela, as mesmas regras:

```kotlin
Cpf.isValid("529.982.247-25")           // true (confere os dígitos verificadores)
Cnpj.format("12abc34501de35")           // "12.ABC.345/01DE-35"  (CNPJ alfanumérico, julho/2026)
Cnpj.isValid("12ABC34501DE35")          // true
Phone.toE164("(13) 99123-4567")         // "+5513991234567"
Cep.isValid("00000-000")                // false
Mask.CPF.unmask("529.982.247-25")       // "52998224725" (para salvar no banco)
```

> **No XML**, não use `android:inputType="number"`: ele descarta `.`, `-` e `/` e a máscara some. Use `android:inputType="phone"` ou `number` com `android:digits="0123456789-"`.

## 2. Dinheiro em centavos

**Caso de uso:** carrinho, conta dividida, gorjeta. Com `Double`, centavos se perdem; `Money` guarda um `Long` de centavos.

```kotlin
val itens = listOf(Money.reais(12, 50), Money.parse("R$ 3,00")!!, Money.parse("0,10")!!, Money.parse("0,20")!!)

itens.sum().format()          // "R$ 15,80"
itens.sum().split(3)          // [R$ 5,27, R$ 5,27, R$ 5,26]: a soma das partes fecha o total
itens.sum().percent(10)       // R$ 1,58
Money.parse("abc")            // null: entrada inválida não quebra o app
```

<p align="center"><img src="../docs/04_dinheiro.png" width="420" alt="Cartão mostrando o total R$ 15,80, contra 15.799999999999999 somando em Double, a divisão por 3 e a gorjeta de 10%"></p>

A mesma soma em `Double` dá `15.799999999999999` (saída real, na imagem). No painel de gastos da Aula 16, 10 gastos somavam `733.0500000000001` em `Double` e **R$ 733,05** em `Money`.

`Money` é uma `value class`: em tempo de execução é só o `Long`, sem custo de objeto. Para guardar no Room, use `money.cents` (coluna `INTEGER`).

## 3. Consulta de CEP

**Caso de uso:** o usuário digita o CEP e o endereço se preenche. Sem Retrofit e sem chave de API: tenta o **ViaCEP** e, se ele estiver fora do ar, a **BrasilAPI**.

```kotlin
private val ceps = CepLookup()

fun buscar(cep: String) = lifecycleScope.launch {      // ou viewModelScope
    when (val r = ceps.lookup(cep)) {
        is CepResult.Found -> rua.setText("${r.address.street}, ${r.address.neighborhood} · ${r.address.city}/${r.address.state}")
        CepResult.NotFound -> aviso.text = "CEP não existe"
        CepResult.Invalid -> aviso.text = "CEP incompleto"
        is CepResult.Failure -> aviso.text = "Sem internet"
    }
}
```

- `lookup` é `suspend` e já roda em `Dispatchers.IO`: pode chamar direto de uma corrotina da tela.
- `r.address.source` diz qual serviço respondeu (`"viacep"` ou `"brasilapi"`).
- Nos testes, aponte para um servidor falso: `CepLookup(viaCepUrl = server.url("/ws/").toString(), brasilApiUrl = ...)` (MockWebServer).

<p align="center"><img src="../docs/apps/cep.png" width="300" alt="App Entrega Certa: CEP 11015-000 resolvido para Avenida Conselheiro Nébias, Paquetá, Santos/SP"></p>

## 4. Pix copia e cola + QR Code

**Caso de uso:** cobrar um valor fixo num quiosque ou numa loja pequena, sem integração com banco. O código segue o padrão BR Code do Banco Central (EMV + CRC16) e qualquer app de banco lê.

```kotlin
val code = Pix.payload(
    key = "+5513991234567",          // CPF/CNPJ só dígitos, e-mail, +55DDDNUMERO ou chave aleatória
    name = "Quiosque do Ze",         // até 25 caracteres (acentos removidos)
    city = "Santos",                 // até 15 caracteres
    amount = Money.parse("25,90"),   // opcional: sem valor, o pagador digita
)
imagem.setImageBitmap(Pix.qrCode(code, 400))
textoCopiaECola.text = code

// Compose
Image(remember(code) { Pix.qrCode(code, 400).asImageBitmap() }, "QR Code do Pix")
SelectionContainer { Text(code) }
```

<p align="center"><img src="../docs/05_pix.png" width="420" alt="QR Code do Pix de R$ 25,90 com o código copia e cola embaixo"></p>

Saída real do teste:

```
00020126360014br.gov.bcb.pix0114+5513991234567520400005303986540525.905802BR5914Quiosque do Ze6006Santos62070503***63047434
```

- `Pix.isValid(code)` confere o CRC de um código recebido (por exemplo, colado pelo usuário).
- `Pix.qrMatrix(code)` devolve a `BitMatrix` do ZXing, para desenhar o QR em Compose ou num PDF.

## 5. Datas em português

```kotlin
BrDates.formatDate(millis)          // "26/11/2026"
BrDates.formatLong(millis)          // "quinta-feira, 26 de novembro de 2026"
BrDates.relative(ontem)             // "ontem" · "hoje" · "há 3 dias" · "em 2 dias"
BrDates.parseDate("31/02/2026")     // null: data impossível não passa
LocalDate.now().toBr()              // "26/11/2026"   (API 26+)
"26/11/2026".toLocalDateBr()        // LocalDate      (API 26+)
```

---

## Testes

A lib tem testes para cada classe (`./gradlew :utilkit:testDebugUnitTest`). Trechos reais da saída:

```
Exemplo do BCB:  00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-4266554400005204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***63041D3D
Gerado pela lib: 00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-4266554400005204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***63041D3D
QR 400x400 lido de volta igual? true
0.1 + 0.2 em Double = 0.30000000000000004 · em Money = R$ 0,30
Digitando um celular: (13 → (13) 9 → (13) 9912-3 → (13) 99123-4567
ViaCEP 503 → reserva: brasilapi · Avenida Conselheiro Nébias, Santos-SP 11015-000
CNPJ alfanumérico 12.ABC.345/01DE-35 válido? true
```

O código Pix gerado é idêntico, caractere por caractere, ao exemplo do Manual do BR Code do Banco Central.

## Problemas comuns

| Sintoma | Causa e solução |
|---|---|
| `IllegalArgumentException: Cannot format given Object as a Number` | `NumberFormat.format(money)` compila (a `value class` vira `Long` só por dentro) mas quebra ao rodar. Use `money.format()`. |
| A máscara não coloca o hífen ou o ponto | O campo tem `inputType="number"`. Troque por `phone` ou acrescente `android:digits="0123456789-"`. |
| `RuntimeException: Method ... in org.json.JSONObject not mocked` no teste do `CepLookup` | O `org.json` do Android só existe no aparelho. Rode o teste com Robolectric: `@RunWith(AndroidJUnit4::class)`. |
| `NetworkOnMainThreadException` | Não acontece com `lookup` (já usa `Dispatchers.IO`), mas ele precisa ser chamado dentro de uma corrotina. |
| `Pix.payload` lança `IllegalArgumentException` | Chave vazia ou valor zero/negativo. Valide antes ou deixe `amount = null`. |

## Usada em

Apps reais das aulas de Programação para Dispositivos Móveis: Entrega Certa (máscara e `CepLookup`), Painel de Gastos (`Money` em gráficos) e a Gibiteca (`Money` no valor da coleção).

<p align="center">
  <img src="../docs/apps/painel.png" width="260" alt="App Painel de Gastos: total R$ 733,05 em 10 gastos, gráficos de barras e de linha">
  <img src="../docs/apps/gibiteca.png" width="260" alt="App Gibiteca: 3 gibis, R$ 134,90">
</p>

## Licença

Apache License 2.0. © 2026 Alessandro Lima · [Keysed](https://keysed.com.br/). Código-fonte: [alefplima/keysed-kits](https://github.com/alefplima/keysed-kits).
