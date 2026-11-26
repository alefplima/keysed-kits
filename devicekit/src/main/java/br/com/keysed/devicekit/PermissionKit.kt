package br.com.keysed.devicekit

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment

/** Resultado de um pedido de permissões. */
sealed interface PermissionResult {
    /** Todas concedidas. */
    data object Granted : PermissionResult
    /** Só parte foi concedida (ex.: localização aproximada em vez da precisa). */
    data class Partial(val granted: Set<String>, val denied: Set<String>) : PermissionResult
    /** Nenhuma concedida. permanently = true: o Android não mostra mais o diálogo; só as Configurações resolvem. */
    data class Denied(val permanently: Boolean) : PermissionResult
}

/**
 * Pede permissões em tempo de execução, explica quando o usuário já negou uma vez
 * e informa quando a negativa é definitiva.
 *
 * ```
 * private val permissions = PermissionKit(this)
 * permissions.request(Manifest.permission.ACCESS_FINE_LOCATION, rationale = "Precisamos da localização para…") { result -> }
 * ```
 * Crie como propriedade da Activity/Fragment. As permissões precisam estar declaradas no AndroidManifest.xml do app.
 */
class PermissionKit private constructor(private val host: Host) {

    constructor(activity: ComponentActivity) : this(Host.of(activity))
    constructor(fragment: Fragment) : this(Host.of(fragment))

    private var pending: ((PermissionResult) -> Unit)? = null
    private var asked: List<String> = emptyList()

    private val launcher = host.caller.registerForActivityResult(RequestMultiplePermissions()) { answer ->
        val activity = host.activity()
        val granted = asked.filter { answer[it] == true || isGranted(activity, it) }.toSet()
        val denied = asked.toSet() - granted
        val result = when {
            denied.isEmpty() -> PermissionResult.Granted
            granted.isNotEmpty() -> PermissionResult.Partial(granted, denied)
            else -> PermissionResult.Denied(permanently = denied.none { activity.shouldShowRequestPermissionRationale(it) })
        }
        pending?.invoke(result); pending = null
    }

    /**
     * Pede as permissões. Se o usuário já negou uma vez e [rationale] foi informado,
     * mostra antes um diálogo com a explicação (Continuar / Agora não).
     */
    fun request(vararg permissions: String, rationale: String? = null, onResult: (PermissionResult) -> Unit) {
        val activity = host.activity()
        val needed = permissions.filter { applies(it) }
        requireDeclared(activity, needed)
        if (needed.all { isGranted(activity, it) }) { onResult(PermissionResult.Granted); return }
        val launch = { asked = needed; pending = onResult; launcher.launch(needed.toTypedArray()) }
        if (rationale != null && needed.any { activity.shouldShowRequestPermissionRationale(it) }) {
            AlertDialog.Builder(activity)
                .setMessage(rationale)
                .setPositiveButton(R.string.devicekit_continue) { _, _ -> launch() }
                .setNegativeButton(R.string.devicekit_not_now) { _, _ -> onResult(PermissionResult.Denied(permanently = false)) }
                .setOnCancelListener { onResult(PermissionResult.Denied(permanently = false)) }
                .show()
        } else launch()
    }

    companion object {
        fun isGranted(context: Context, permission: String): Boolean =
            !applies(permission) || ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

        /** Abre a tela de detalhes do app nas Configurações (para quando a negativa é definitiva). */
        fun openAppSettings(context: Context) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }

        /** Permissões que não existem na versão do aparelho contam como concedidas (ex.: notificação antes do Android 13). */
        internal fun applies(permission: String): Boolean = when (permission) {
            Manifest.permission.POST_NOTIFICATIONS -> Build.VERSION.SDK_INT >= 33
            else -> true
        }

        internal fun requireDeclared(context: Context, permissions: List<String>) {
            @Suppress("DEPRECATION")
            val declared = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
                .requestedPermissions.orEmpty().toSet()
            val missing = permissions.filterNot { it in declared }
            check(missing.isEmpty()) {
                "Declare no AndroidManifest.xml: " + missing.joinToString { "<uses-permission android:name=\"$it\" />" }
            }
        }
    }
}
