package br.com.keysed.utilkit

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PixTest {
    @Test fun crcDeReferencia() {
        assertEquals("29B1", Pix.crc16("123456789"))   // valor de verificação do CRC-16/CCITT-FALSE
    }

    @Test fun exemploOficialDoBancoCentral() {
        // Manual de Padrões para Iniciação do Pix, v2.10.0, seção 2.6 (QR Code estático), CRC 0x1D3D
        val oficial = "00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-4266554400005204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***63041D3D"
        val nosso = Pix.payload(key = "123e4567-e12b-12d1-a456-426655440000", name = "Fulano de Tal", city = "BRASILIA")
        println("Exemplo do BCB:  $oficial")
        println("Gerado pela lib: $nosso")
        assertEquals(oficial, nosso)
        assertTrue(Pix.isValid(oficial))
        assertFalse(Pix.isValid(oficial.replace("Fulano", "Ciclano")))
    }

    @Test fun cobrancaComValorEQr() {
        val code = Pix.payload(key = Phone.toE164("(13) 99123-4567")!!, name = "Quiosque do Zé · Gonzaga e Cia Ltda",
            city = "São Vicente", amount = Money.parse("25,90"), txid = "PEDIDO-42", description = "Açaí 500 ml")
        println("Copia e cola: $code")
        assertTrue(code.contains("5405" + "25.90"))
        assertTrue(code.contains("5924Quiosque do Ze Gonzaga e6011"))   // sem acento, cortado em 25 e sem espaço sobrando
        assertTrue(code.contains("6011Sao Vicente"))
        assertTrue(code.contains("0508PEDIDO42"))
        assertTrue(Pix.isValid(code))
        // O QR gerado é lido de volta por um leitor de QR (ZXing) e devolve o mesmo texto
        val m = Pix.qrMatrix(code, 400)
        val px = IntArray(m.width * m.height) { i -> if (m.get(i % m.width, i / m.width)) 0xFF000000.toInt() else -1 }
        val lido = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(m.width, m.height, px)))).text
        println("QR ${m.width}x${m.height} lido de volta igual? ${lido == code}")
        assertEquals(code, lido)
    }
}
