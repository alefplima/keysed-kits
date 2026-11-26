package br.com.keysed.utilkit

import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MaskTest {
    @Test fun mascaras() {
        assertEquals("529.982.247-25", Mask.CPF.apply("52998224725"))
        assertEquals("529.98", Mask.CPF.apply("52998"))
        assertEquals("12.ABC.345/01DE-35", Mask.CNPJ.apply("12abc34501de35"))
        assertEquals("(13) 3234-5678", Mask.PHONE.apply("1332345678"))
        assertEquals("(13) 99123-4567", Mask.PHONE.apply("13991234567"))
        assertEquals("11015-000", Mask.CEP.apply("11015000"))
        assertEquals("52998224725", Mask.CPF.unmask("529.982.247-25"))
    }

    @Test fun editTextDigitando() {
        val campo = EditText(ApplicationProvider.getApplicationContext())
        campo.mask(Mask.PHONE)
        val visto = mutableListOf<String>()
        for (c in "13991234567") { campo.append(c.toString()); visto += campo.text.toString() }
        println("Digitando um celular: " + visto.filterIndexed { i, _ -> i in listOf(1, 2, 6, 10) }.joinToString(" → "))
        assertEquals("(13) 99123-4567", campo.text.toString())
    }
}
