package br.com.keysed.utilkit

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Address(
    val cep: String,
    val street: String,
    val neighborhood: String,
    val city: String,
    val state: String,
    /** Qual serviço respondeu: "viacep" ou "brasilapi". */
    val source: String,
)

sealed interface CepResult {
    data class Found(val address: Address) : CepResult
    data object NotFound : CepResult
    data object Invalid : CepResult
    data class Failure(val cause: Throwable) : CepResult
}

/**
 * Consulta de CEP sem Retrofit: tenta o ViaCEP e, se ele falhar (rede ou erro do servidor), a BrasilAPI.
 *
 * ```
 * when (val r = CepLookup().lookup("11015-000")) {
 *     is CepResult.Found -> r.address.city   // "Santos"
 *     CepResult.NotFound -> …
 * }
 * ```
 */
class CepLookup(
    private val viaCepUrl: String = "https://viacep.com.br/ws/",
    private val brasilApiUrl: String = "https://brasilapi.com.br/api/cep/v1/",
    private val timeoutMs: Int = 5000,
) {
    suspend fun lookup(cep: String): CepResult = withContext(Dispatchers.IO) {
        val digits = cep.onlyDigits()
        if (!Cep.isValid(digits)) return@withContext CepResult.Invalid
        try {
            viaCep(digits)
        } catch (first: IOException) {
            try { brasilApi(digits) } catch (second: IOException) { CepResult.Failure(second.apply { addSuppressed(first) }) }
        }
    }

    private fun viaCep(cep: String): CepResult {
        val (code, body) = get("$viaCepUrl$cep/json/")
        if (code == 400) return CepResult.Invalid
        if (code != 200) throw IOException("ViaCEP HTTP $code")
        val j = JSONObject(body)
        if (j.optString("erro") == "true" || j.optBoolean("erro", false)) return CepResult.NotFound
        return CepResult.Found(Address(j.optString("cep"), j.optString("logradouro"), j.optString("bairro"),
            j.optString("localidade"), j.optString("uf"), "viacep"))
    }

    private fun brasilApi(cep: String): CepResult {
        val (code, body) = get("$brasilApiUrl$cep")
        if (code == 404) return CepResult.NotFound
        if (code == 400) return CepResult.Invalid
        if (code != 200) throw IOException("BrasilAPI HTTP $code")
        val j = JSONObject(body)
        return CepResult.Found(Address(Cep.format(j.optString("cep")), j.optString("street"), j.optString("neighborhood"),
            j.optString("city"), j.optString("state"), "brasilapi"))
    }

    private fun get(url: String): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
        c.setRequestProperty("Accept", "application/json")
        try {
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to (stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "")
        } finally {
            c.disconnect()
        }
    }
}
