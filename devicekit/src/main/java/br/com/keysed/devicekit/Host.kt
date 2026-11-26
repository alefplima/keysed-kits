package br.com.keysed.devicekit

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultCaller
import androidx.fragment.app.Fragment
import androidx.lifecycle.LifecycleOwner

/** Quem hospeda os pedidos: uma Activity ou um Fragment. */
internal class Host(
    val caller: ActivityResultCaller,
    val owner: LifecycleOwner,
    val activity: () -> Activity,
) {
    companion object {
        fun of(activity: ComponentActivity) = Host(activity, activity) { activity }
        fun of(fragment: Fragment) = Host(fragment, fragment) { fragment.requireActivity() }
    }
}
