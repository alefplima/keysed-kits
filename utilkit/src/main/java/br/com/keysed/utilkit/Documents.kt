package br.com.keysed.utilkit

/** Só os dígitos (ou letras e dígitos) de um texto digitado com pontos, traços e barras. */
internal fun String.onlyDigits() = filter { it.isDigit() }
internal fun String.onlyAlnum() = uppercase().filter { it.isLetterOrDigit() && it.code < 128 }

/** CPF: 11 dígitos, dois verificadores pelo módulo 11. */
object Cpf {
    fun isValid(value: String): Boolean {
        val d = value.onlyDigits()
        if (d.length != 11 || d.all { it == d[0] }) return false
        return d.substring(9) == checkDigits(d.substring(0, 9))
    }

    /** "12345678909" → "123.456.789-09". Texto que não tem 11 dígitos volta como veio. */
    fun format(value: String): String {
        val d = value.onlyDigits()
        return if (d.length == 11) "${d.substring(0, 3)}.${d.substring(3, 6)}.${d.substring(6, 9)}-${d.substring(9)}" else value
    }

    internal fun checkDigits(base9: String): String {
        var digits = base9
        repeat(2) {
            val sum = digits.mapIndexed { i, c -> (c - '0') * (digits.length + 1 - i) }.sum()
            val r = sum % 11
            digits += if (r < 2) "0" else (11 - r).toString()
        }
        return digits.substring(9)
    }
}

/**
 * CNPJ, inclusive o ALFANUMÉRICO da Receita Federal (a partir de julho de 2026):
 * 12 caracteres (letras maiúsculas ou dígitos) + 2 dígitos verificadores.
 * Cada caractere vale (código ASCII − 48): "0"→0 … "9"→9, "A"→17 … "Z"→42; módulo 11 com pesos 2..9.
 */
object Cnpj {
    fun isValid(value: String): Boolean {
        val c = value.onlyAlnum()
        if (c.length != 14 || !c.substring(12).all { it.isDigit() }) return false
        if (c.all { it == c[0] }) return false
        return c.substring(12) == checkDigits(c.substring(0, 12))
    }

    /** "12ABC34501DE35" → "12.ABC.345/01DE-35". */
    fun format(value: String): String {
        val c = value.onlyAlnum()
        return if (c.length == 14) "${c.substring(0, 2)}.${c.substring(2, 5)}.${c.substring(5, 8)}/${c.substring(8, 12)}-${c.substring(12)}" else value
    }

    internal fun checkDigits(base12: String): String {
        var chars = base12
        repeat(2) {
            var weight = 2
            var sum = 0
            for (i in chars.indices.reversed()) {
                sum += (chars[i].code - 48) * weight
                weight = if (weight == 9) 2 else weight + 1
            }
            val r = sum % 11
            chars += if (r < 2) "0" else (11 - r).toString()
        }
        return chars.substring(12)
    }
}

/** Telefone brasileiro: DDD (11..99) + 8 dígitos (fixo) ou 9 dígitos começando com 9 (celular). Aceita +55 na frente. */
object Phone {
    fun isValid(value: String): Boolean {
        val d = national(value) ?: return false
        val ddd = d.substring(0, 2).toInt()
        if (ddd < 11 || ddd > 99 || d[2] == '0') return false
        return d.length == 10 && d[2] in '2'..'5' || d.length == 11 && d[2] == '9'
    }

    /** "13991234567" → "(13) 99123-4567"; "1332345678" → "(13) 3234-5678". */
    fun format(value: String): String {
        val d = national(value) ?: return value
        return if (d.length == 11) "(${d.substring(0, 2)}) ${d.substring(2, 7)}-${d.substring(7)}"
        else "(${d.substring(0, 2)}) ${d.substring(2, 6)}-${d.substring(6)}"
    }

    /** Formato internacional (E.164), o mesmo das chaves Pix de telefone: "+5513991234567". */
    fun toE164(value: String): String? = national(value)?.let { "+55$it" }

    private fun national(value: String): String? {
        var d = value.onlyDigits()
        if (d.length in 12..13 && d.startsWith("55")) d = d.substring(2)
        return d.takeIf { it.length == 10 || it.length == 11 }
    }
}

/** CEP: 8 dígitos. */
object Cep {
    fun isValid(value: String) = value.onlyDigits().length == 8 && value.onlyDigits() != "00000000"
    /** "11015000" → "11015-000". */
    fun format(value: String): String {
        val d = value.onlyDigits()
        return if (d.length == 8) "${d.substring(0, 5)}-${d.substring(5)}" else value
    }
}
