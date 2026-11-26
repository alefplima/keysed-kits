package br.com.keysed.utilkit

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.text.Normalizer

/**
 * Pix "copia e cola" ESTÁTICO (padrão BR Code do Banco Central, Manual de Padrões para Iniciação do Pix)
 * e o QR Code correspondente.
 *
 * ```
 * val code = Pix.payload(key = "+5513991234567", name = "Quiosque do Ze", city = "Santos", amount = Money.reais(25))
 * imageView.setImageBitmap(Pix.qrCode(code, 600))
 * ```
 * O QR estático não confirma o pagamento: para saber se foi pago, o recebedor consulta o próprio banco (API Pix).
 */
object Pix {
    private const val GUI = "br.gov.bcb.pix"

    /**
     * Monta o código. [key]: chave Pix no formato do DICT (CPF/CNPJ só dígitos, e-mail, "+55DDDNUMERO" ou aleatória).
     * [name] até 25 e [city] até 15 caracteres (acentos são removidos; o excesso é cortado).
     * [txid]: até 25 letras/dígitos; sem txid, usa "***". [description]: texto livre mostrado ao pagador.
     */
    fun payload(
        key: String,
        name: String,
        city: String,
        amount: Money? = null,
        txid: String? = null,
        description: String? = null,
    ): String {
        val k = key.trim()
        require(k.isNotEmpty()) { "Chave Pix vazia" }
        require(amount == null || amount.cents > 0) { "Valor deve ser positivo" }
        val id = txid?.filter { it.isLetterOrDigit() && it.code < 128 }?.take(25)?.ifEmpty { null } ?: "***"

        val gui = tlv("00", GUI)
        val chave = tlv("01", k)
        var account = gui + chave
        require(account.length <= 99) { "Chave Pix longa demais" }
        description?.let { clean(it) }?.takeIf { it.isNotBlank() }?.let { d ->
            val room = 99 - account.length - 4
            if (room > 0) account += tlv("02", d.take(room))
        }

        val sb = StringBuilder()
            .append(tlv("00", "01"))
            .append(tlv("26", account))
            .append(tlv("52", "0000"))
            .append(tlv("53", "986"))
        amount?.let { sb.append(tlv("54", it.toDecimalString())) }
        sb.append(tlv("58", "BR"))
            .append(tlv("59", clean(name).take(25).trim().ifEmpty { "NA" }))
            .append(tlv("60", clean(city).take(15).trim().ifEmpty { "NA" }))
            .append(tlv("62", tlv("05", id)))
            .append("6304")
        return sb.append(crc16(sb.toString())).toString()
    }

    /** Confere se um "copia e cola" está íntegro (o CRC do final bate com o conteúdo). */
    fun isValid(payload: String): Boolean {
        val p = payload.trim()
        if (p.length < 8 || p.substring(p.length - 8, p.length - 4) != "6304") return false
        return crc16(p.dropLast(4)) == p.takeLast(4).uppercase()
    }

    /** QR Code do código, em preto e branco, com [sizePx] de lado. */
    fun qrCode(payload: String, sizePx: Int = 512): Bitmap {
        val m = qrMatrix(payload, sizePx)
        val pixels = IntArray(m.width * m.height) { i -> if (m.get(i % m.width, i / m.width)) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, m.width, m.height, Bitmap.Config.ARGB_8888)
    }

    /** A matriz do QR (útil em testes ou para desenhar em outro lugar). */
    fun qrMatrix(payload: String, sizePx: Int = 512): BitMatrix =
        QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx,
            mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2, EncodeHintType.CHARACTER_SET to "UTF-8"))

    /** CRC-16/CCITT-FALSE (polinômio 0x1021, valor inicial 0xFFFF), 4 dígitos hexadecimais maiúsculos. */
    fun crc16(text: String): String {
        var crc = 0xFFFF
        for (b in text.toByteArray(Charsets.UTF_8)) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1 }
            crc = crc and 0xFFFF
        }
        return "%04X".format(crc)
    }

    private fun tlv(id: String, value: String): String {
        require(value.length <= 99) { "Campo $id passa de 99 caracteres" }
        return id + value.length.toString().padStart(2, '0') + value
    }

    /** Remove acentos e caracteres fora do ASCII imprimível. */
    private fun clean(s: String): String =
        Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").filter { it.code in 32..126 }.replace(Regex(" {2,}"), " ").trim()
}
