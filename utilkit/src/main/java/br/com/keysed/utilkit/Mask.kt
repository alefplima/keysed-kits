package br.com.keysed.utilkit

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText

/**
 * Máscara de digitação. No padrão: '#' = dígito, 'A' = letra ou dígito (maiúscula), qualquer outro = literal.
 *
 * Views: `editText.mask(Mask.CPF)`
 * Compose: `onValueChange = { text = Mask.CPF.apply(it) }`
 */
class Mask(private vararg val patterns: String) {

    /** Aplica a máscara ao texto (ignora o que já era pontuação). Com vários padrões, usa o primeiro que comporta o texto. */
    fun apply(input: String): String {
        val raw = input.uppercase().filter { it.isLetterOrDigit() && it.code < 128 }
        val pattern = patterns.firstOrNull { p -> p.count { it == '#' || it == 'A' } >= raw.length } ?: patterns.last()
        val out = StringBuilder()
        var i = 0
        for (ch in pattern) {
            if (i >= raw.length) break
            when (ch) {
                '#' -> { while (i < raw.length && !raw[i].isDigit()) i++; if (i < raw.length) out.append(raw[i++]) else break }
                'A' -> out.append(raw[i++])
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    /** O texto sem a máscara (só letras e dígitos). */
    fun unmask(input: String) = input.uppercase().filter { it.isLetterOrDigit() && it.code < 128 }

    companion object {
        val CPF = Mask("###.###.###-##")
        val CNPJ = Mask("AA.AAA.AAA/AAAA-##")
        val CEP = Mask("#####-###")
        /** Fixo (10 dígitos) ou celular (11 dígitos): o formato muda sozinho. */
        val PHONE = Mask("(##) ####-####", "(##) #####-####")
        val DATE = Mask("##/##/####")
    }
}

/** Liga a máscara a um EditText: formata enquanto o usuário digita. */
fun EditText.mask(mask: Mask) {
    addTextChangedListener(object : TextWatcher {
        private var editing = false
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            if (editing || s == null) return
            val formatted = mask.apply(s.toString())
            if (formatted != s.toString()) {
                editing = true
                s.replace(0, s.length, formatted)
                editing = false
            }
        }
    })
}
