package br.com.keysed.utilkit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun contas() {
        val conta = listOf(Money.reais(12, 50), Money.parse("R$ 3,00")!!, Money.parse("1.234,56")!!).sum()
        assertEquals("R$ 1.250,06", conta.format())
        assertEquals(Money(125), Money(1250).percent(10))
        assertEquals(Money(13), Money(125).percent(10))   // 12,5 centavos → 13 (meio sobe)
        val partes = Money(10000).split(3)
        assertEquals(listOf(Money(3334), Money(3333), Money(3333)), partes)
        assertEquals(Money(10000), partes.sum())
        assertEquals("-R$ 5,00", Money(-500).format())
        assertEquals("1234.56", Money(123456).toDecimalString())
        assertNull(Money.parse("doze reais")); assertNull(Money.parse("1,234"))
        println("0.1 + 0.2 em Double = ${0.1 + 0.2} · em Money = ${(Money.parse("0,10")!! + Money.parse("0,20")!!).format()}")
        println("Conta: ${conta.format()} · 10%: ${conta.percent(10)} · R$ 100,00 em 3: ${partes.joinToString { it.format(false) }}")
    }
}
