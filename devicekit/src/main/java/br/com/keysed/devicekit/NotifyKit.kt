package br.com.keysed.devicekit

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.atomic.AtomicInteger

/**
 * Notificações locais sem cerimônia: canal, permissão do Android 13 e toque que abre o app.
 *
 * ```
 * NotifyKit.show(context, "Check-in feito", "Você está no Gonzaga")
 * notify.requestPermission(permissionKit) { allowed -> }   // Android 13+
 * ```
 * Declare POST_NOTIFICATIONS no AndroidManifest.xml para o Android 13+.
 */
object NotifyKit {
    const val DEFAULT_CHANNEL = "devicekit_default"
    private val nextId = AtomicInteger(1000)

    /** Cria (ou atualiza) um canal. No Android 7 e anteriores não faz nada. */
    fun channel(context: Context, id: String, name: String, importance: Int = NotificationManager.IMPORTANCE_DEFAULT, description: String? = null) {
        if (Build.VERSION.SDK_INT < 26) return
        val ch = NotificationChannel(id, name, importance).apply { this.description = description }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** true se o app pode notificar agora (permissão no Android 13+ e notificações ligadas). */
    fun canNotify(context: Context): Boolean =
        PermissionKit.isGranted(context, Manifest.permission.POST_NOTIFICATIONS) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Pede a permissão de notificação (só tem efeito no Android 13+). */
    fun requestPermission(permissions: PermissionKit, rationale: String? = null, onResult: (Boolean) -> Unit) =
        permissions.request(Manifest.permission.POST_NOTIFICATIONS, rationale = rationale) { onResult(it == PermissionResult.Granted) }

    /**
     * Mostra uma notificação. Devolve o id, ou null se não pôde notificar.
     * Sem canal informado, usa um canal padrão criado na hora. O toque abre [open] (padrão: a tela inicial do app).
     */
    fun show(
        context: Context,
        title: String,
        text: String,
        channelId: String = DEFAULT_CHANNEL,
        @DrawableRes smallIcon: Int = R.drawable.devicekit_ic_notification,
        open: Class<out Activity>? = null,
        id: Int = nextId.incrementAndGet(),
    ): Int? {
        if (!canNotify(context)) return null
        if (channelId == DEFAULT_CHANNEL) channel(context, DEFAULT_CHANNEL, context.getString(R.string.devicekit_channel_default))
        val intent = open?.let { Intent(context, it) } ?: context.packageManager.getLaunchIntentForPackage(context.packageName)
        val tap = intent?.let { PendingIntent.getActivity(context, id, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
        val n = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(id, n); id
        } catch (e: SecurityException) {   // a permissão pode ser revogada a qualquer momento
            null
        }
    }
}
