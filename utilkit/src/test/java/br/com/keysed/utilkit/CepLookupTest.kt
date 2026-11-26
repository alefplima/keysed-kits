package br.com.keysed.utilkit

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CepLookupTest {
    private val via = MockWebServer()
    private val brasil = MockWebServer()
    private lateinit var cep: CepLookup

    @Before fun subir() {
        via.start(); brasil.start()
        cep = CepLookup(via.url("/ws/").toString(), brasil.url("/api/cep/v1/").toString(), 2000)
    }
    @After fun descer() { via.close(); brasil.close() }

    private fun json(body: String, code: Int = 200) = MockResponse.Builder().code(code).body(body).build()

    @Test fun viaCepResponde() = runTest {
        via.enqueue(json("""{"cep":"11015-000","logradouro":"Avenida Conselheiro Nébias","bairro":"Paquetá","localidade":"Santos","uf":"SP"}"""))
        val r = cep.lookup("11015-000")
        println("ViaCEP → $r · pedido: ${via.takeRequest().target}")
        assertEquals("Santos", (r as CepResult.Found).address.city)
    }

    @Test fun naoExiste() = runTest {
        via.enqueue(json("""{"erro": "true"}"""))
        assertEquals(CepResult.NotFound, cep.lookup("99999999"))
        assertEquals(CepResult.Invalid, cep.lookup("123"))
        assertEquals(0, brasil.requestCount)
    }

    @Test fun viaCepForaDoArUsaBrasilApi() = runTest {
        via.enqueue(json("indisponível", 503))
        brasil.enqueue(json("""{"cep":"11015000","state":"SP","city":"Santos","neighborhood":"Paquetá","street":"Avenida Conselheiro Nébias","service":"open-cep"}"""))
        val r = cep.lookup("11015000") as CepResult.Found
        println("ViaCEP 503 → reserva: ${r.address.source} · ${r.address.street}, ${r.address.city}-${r.address.state} ${r.address.cep}")
        assertEquals("brasilapi", r.address.source)
        assertTrue(brasil.requestCount == 1)
    }
}
