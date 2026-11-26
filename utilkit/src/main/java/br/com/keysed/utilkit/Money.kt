package br.com.keysed.utilkit

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Dinheiro em CENTAVOS (Long): sem os erros de arredondamento do Double (0.1 + 0.2 != 0.3).
 *
 * ```
 * val total = Money.reais(12, 50) + Money.parse("R$ 3,00")!!   // R$ 15,50
 * total.format()                                               // "R$ 15,50"
 * total.percent(10)                                            // R$ 1,55 (gorjeta de 10%)
 * ```
 */
@JvmInline
value class Money(val cents: Long) : Comparable<Money> {

    operator fun plus(other: Money) = Money(cents + other.cents)
    operator fun minus(other: Money) = Money(cents - other.cents)
    operator fun times(quantity: Int) = Money(cents * quantity)
    override fun compareTo(other: Money) = cents.compareTo(other.cents)

    /** Porcentagem do valor, arredondada para o centavo mais próximo (meio centavo sobe). */
    fun percent(percent: Number): Money =
        Money(BigDecimal(cents).multiply(BigDecimal(percent.toString())).divide(BigDecimal(100), 0, RoundingMode.HALF_UP).toLong())

    /** Divide em [parts] partes que somam exatamente o total (os centavos que sobram vão para as primeiras). */
    fun split(parts: Int): List<Money> {
        require(parts > 0)
        val base = cents / parts
        val rest = (cents % parts).toInt()
        return List(parts) { i -> Money(base + if (i < rest) 1 else 0) }
    }

    /** "R$ 1.234,56" (com o sinal de menos na frente se for negativo). */
    fun format(symbol: Boolean = true): String {
        val abs = kotlin.math.abs(cents)
        val reais = (abs / 100).toString().reversed().chunked(3).joinToString(".").reversed()
        val text = "$reais,${(abs % 100).toString().padStart(2, '0')}"
        return (if (cents < 0) "-" else "") + (if (symbol) "R$ " else "") + text
    }

    /** Valor em reais com ponto decimal, como pedem o Pix e as APIs: "1234.56". */
    fun toDecimalString(): String = BigDecimal(cents).movePointLeft(2).setScale(2).toPlainString()

    override fun toString() = format()

    companion object {
        val ZERO = Money(0)
        fun reais(reais: Long, cents: Int = 0) = Money(reais * 100 + cents)

        /** Lê "R$ 1.234,56", "1234,56", "12,5" ou "1.234". Devolve null se não for um valor. */
        fun parse(text: String): Money? {
            var t = text.replace("R$", "").replace("\u00A0", "").trim()
            val negative = t.startsWith("-")
            t = t.removePrefix("-").trim()
            if (t.isEmpty() || !t.all { it.isDigit() || it == '.' || it == ',' }) return null
            val parts = t.replace(".", "").split(",")
            if (parts.size > 2 || parts[0].isEmpty() && (parts.size == 1)) return null
            val reais = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
            val dec = if (parts.size == 2) parts[1].padEnd(2, '0').take(2).toIntOrNull() ?: return null else 0
            if (parts.size == 2 && parts[1].length > 2) return null
            val c = reais * 100 + dec
            return Money(if (negative) -c else c)
        }
    }
}

/** Soma de uma lista de valores. */
fun Iterable<Money>.sum(): Money = Money(sumOf { it.cents })
