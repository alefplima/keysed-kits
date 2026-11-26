package br.com.keysed.devicekit

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.annotation.VisibleForTesting
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import java.io.File

/**
 * Câmera e galeria com uma linha (sucessora da EasyCam).
 *
 * ```
 * private val photos = PhotoKit(this, onCancel = { ... }) { uri -> image.load(uri) }
 * photos.takePhoto()   // câmera: foto INTEIRA em files/devicekit/photos
 * photos.pickPhoto()   // Photo Picker: só a foto escolhida
 * ```
 * Nenhuma permissão é necessária. Não declare CAMERA: declarada e não concedida, a câmera lança SecurityException.
 * Crie como propriedade da Activity/Fragment, antes de a tela aparecer.
 */
class PhotoKit private constructor(
    private val host: Host,
    private val onCancel: () -> Unit,
    private val onPhoto: (Uri) -> Unit,
) {
    constructor(activity: ComponentActivity, onCancel: () -> Unit = {}, onPhoto: (Uri) -> Unit) :
        this(Host.of(activity), onCancel, onPhoto)

    constructor(fragment: Fragment, onCancel: () -> Unit = {}, onPhoto: (Uri) -> Unit) :
        this(Host.of(fragment), onCancel, onPhoto)

    private var target: Uri? = null
    private var targetFile: File? = null

    private val camera = host.caller.registerForActivityResult(TakePicture()) { saved ->
        val uri = target
        if (saved && uri != null) onPhoto(uri) else { targetFile?.delete(); onCancel() }
        target = null; targetFile = null
    }

    private val gallery = host.caller.registerForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) onPhoto(uri) else onCancel()
    }

    /** Abre o app de câmera. Sem app de câmera no aparelho, chama onCancel. */
    fun takePhoto() {
        val ctx = host.activity()
        val file = File(photosDir(ctx).apply { mkdirs() }, "photo_${System.currentTimeMillis()}.jpg")
        val uri = uriFor(ctx, file)
        target = uri; targetFile = file
        try {
            camera.launch(uri)
        } catch (e: ActivityNotFoundException) {
            file.delete(); target = null; targetFile = null; onCancel()
        }
    }

    /** Abre o Photo Picker do sistema (só imagens). */
    fun pickPhoto() = gallery.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))

    companion object {
        /** Pasta privada onde ficam as fotos tiradas com takePhoto(). */
        fun photosDir(context: Context) = File(context.filesDir, "devicekit/photos")

        /** Arquivo → content://. Trocável SÓ em testes (Robolectric no Windows): { _, f -> Uri.fromFile(f) } */
        @VisibleForTesting
        var uriFor: (Context, File) -> Uri = { ctx, file ->
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.devicekit", file)
        }
    }
}
