package br.com.keysed.utilkit

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
class BrDatesTest {
    private val sp = TimeZone.getTimeZone("America/Sao_Paulo")

    @Test fun datas() {
        val millis = BrDates.parseDate("26/11/2026", sp)!!
        assertEquals("26/11/2026", BrDates.formatDate(millis, sp))
        assertEquals("26/11/2026 00:00", BrDates.formatDateTime(millis, sp))
        assertNull(BrDates.parseDate("31/02/2026", sp))
        val dia = 24 * 3600 * 1000L
        assertEquals("ontem", BrDates.relative(millis - dia, millis, sp))
        assertEquals("há 3 dias", BrDates.relative(millis - 3 * dia, millis, sp))
        assertEquals("amanhã", BrDates.relative(millis + dia, millis, sp))
        assertEquals("26/11/2026", LocalDate.of(2026, 11, 26).toBr())
        assertEquals(LocalDate.of(2026, 11, 26), "26/11/2026".toLocalDateBr())
        assertNull("31/02/2026".toLocalDateBr())
        println("${BrDates.formatLong(millis, sp)} · 31/02/2026 existe? ${BrDates.parseDate("31/02/2026", sp) != null}")
    }
}
