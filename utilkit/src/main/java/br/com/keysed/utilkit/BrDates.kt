package br.com.keysed.utilkit

import android.os.Build
import androidx.annotation.RequiresApi
import java.text.ParseException
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Datas no padrão brasileiro. Funciona com milissegundos (qualquer Android) e com java.time (Android 8+ ou desugaring). */
object BrDates {
    val LOCALE: Locale = Locale.forLanguageTag("pt-BR")

    private fun fmt(p: String, tz: TimeZone) = SimpleDateFormat(p, LOCALE).apply { timeZone = tz; isLenient = false }

    /** 1795700000000 → "26/11/2026". */
    fun formatDate(millis: Long, tz: TimeZone = TimeZone.getDefault()): String = fmt("dd/MM/yyyy", tz).format(Date(millis))

    /** → "26/11/2026 14:30". */
    fun formatDateTime(millis: Long, tz: TimeZone = TimeZone.getDefault()): String = fmt("dd/MM/yyyy HH:mm", tz).format(Date(millis))

    /** → "quinta-feira, 26 de novembro de 2026". */
    fun formatLong(millis: Long, tz: TimeZone = TimeZone.getDefault()): String = fmt("EEEE, d 'de' MMMM 'de' yyyy", tz).format(Date(millis))

    /** "26/11/2026" → milissegundos à meia-noite, ou null se a data não existe (ex.: 31/02/2026). */
    fun parseDate(text: String, tz: TimeZone = TimeZone.getDefault()): Long? =
        try { fmt("dd/MM/yyyy", tz).parse(text.trim())?.time } catch (e: ParseException) { null }

    /** "hoje", "ontem", "amanhã", "há 3 dias", "em 2 dias". */
    fun relative(millis: Long, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): String {
        fun day(m: Long) = Calendar.getInstance(tz).apply {
            timeInMillis = m; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val days = Math.round((day(millis) - day(now)).toDouble() / TimeUnit.DAYS.toMillis(1)).toInt()
        return when (days) {
            0 -> "hoje"
            -1 -> "ontem"
            1 -> "amanhã"
            in Int.MIN_VALUE..-2 -> "há ${-days} dias"
            else -> "em $days dias"
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
private val BR_DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu", BrDates.LOCALE).withResolverStyle(ResolverStyle.STRICT)

@RequiresApi(Build.VERSION_CODES.O)
private val BR_DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm", BrDates.LOCALE).withResolverStyle(ResolverStyle.STRICT)

/** LocalDate → "26/11/2026". */
@RequiresApi(Build.VERSION_CODES.O)
fun LocalDate.toBr(): String = format(BR_DATE)

/** LocalDateTime → "26/11/2026 14:30". */
@RequiresApi(Build.VERSION_CODES.O)
fun LocalDateTime.toBr(): String = format(BR_DATE_TIME)

/** "26/11/2026" → LocalDate, ou null. */
@RequiresApi(Build.VERSION_CODES.O)
fun String.toLocalDateBr(): LocalDate? = try { LocalDate.parse(trim(), BR_DATE) } catch (e: DateTimeParseException) { null }
