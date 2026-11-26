package br.com.keysed.utilkit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentsTest {
    @Test fun cpf() {
        assertTrue(Cpf.isValid("529.982.247-25"))
        assertFalse(Cpf.isValid("529.982.247-26"))
        assertFalse(Cpf.isValid("111.111.111-11"))
        assertEquals("529.982.247-25", Cpf.format("52998224725"))
        println("CPF 529.982.247-25 válido? ${Cpf.isValid("529.982.247-25")} · 111.111.111-11? ${Cpf.isValid("111.111.111-11")}")
    }

    @Test fun cnpjNumericoEAlfanumerico() {
        // Exemplos do Manual de Padrões para Iniciação do Pix (BCB, v2.10.0, seção 2.5.1)
        assertTrue(Cnpj.isValid("00038166000105"))
        assertTrue(Cnpj.isValid("12ABC34501DE35"))
        assertTrue(Cnpj.isValid("12.abc.345/01de-35"))
        assertFalse(Cnpj.isValid("12ABC34501DE36"))
        assertEquals("12.ABC.345/01DE-35", Cnpj.format("12abc34501de35"))
        println("CNPJ 00.038.166/0001-05 válido? ${Cnpj.isValid("00038166000105")}")
        println("CNPJ alfanumérico ${Cnpj.format("12ABC34501DE35")} válido? ${Cnpj.isValid("12ABC34501DE35")} · dígitos calculados: ${Cnpj.checkDigits("12ABC34501DE")}")
    }

    @Test fun telefoneECep() {
        assertTrue(Phone.isValid("(13) 99123-4567"))
        assertTrue(Phone.isValid("1332345678"))
        assertFalse(Phone.isValid("13 8123-45"))
        assertFalse(Phone.isValid("13812345678"))
        assertEquals("(13) 99123-4567", Phone.format("+55 13 99123-4567"))
        assertEquals("+5513991234567", Phone.toE164("(13) 99123-4567"))
        assertTrue(Cep.isValid("11015-000")); assertFalse(Cep.isValid("1101-500"))
        assertEquals("11015-000", Cep.format("11015000"))
        println("Telefone ${Phone.format("13991234567")} → Pix ${Phone.toE164("13991234567")} · CEP ${Cep.format("11015000")}")
    }
}
