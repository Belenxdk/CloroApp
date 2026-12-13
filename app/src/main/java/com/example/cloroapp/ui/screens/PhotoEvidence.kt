package com.example.cloroapp.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import com.example.cloroapp.network.userMessage
import kotlinx.coroutines.*

@Composable
fun PhotoEvidence(point: String, vm: com.example.cloroapp.viewmodel.CloroViewModel) {
    val namespace = vm.evidenceNamespace()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val folder = remember(point, namespace) {
        require(point.matches(Regex("[a-zA-Z0-9_-]{1,100}")))
        val root = if (namespace == "local") "evidence" else "evidence-server/$namespace"
        File(context.filesDir, "$root/$point")
    }
    val cache = remember { File(context.cacheDir, "camera") }
    var pending by rememberSaveable(point, namespace) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var photos by remember(folder) { mutableStateOf(evidenceFiles(folder)) }
    var status by remember(folder) { mutableStateOf("") }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
        val name = pending
        pending = null
        if (name != null) {
            val source = File(cache, name)
            if (captured) {
                saving = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { saveEvidence(source, folder) }
                        photos = evidenceFiles(folder)
                        status = "Foto guardada"
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        status = "No se pudo guardar la foto"
                    } finally {
                        source.delete()
                        saving = false
                    }
                }
            } else {
                source.delete()
                status = "Captura cancelada"
            }
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Evidencia fotográfica", style = MaterialTheme.typography.titleMedium)
            Text(if (vm.demo) "Fotos del punto guardadas en este dispositivo." else "Puedes compartir una foto con los usuarios autorizados de la granja.")
            Button(enabled = pending == null && !saving, onClick = {
                var target: File? = null
                try {
                    check(cache.isDirectory || cache.mkdirs())
                    target = File.createTempFile("${System.currentTimeMillis()}-", ".jpg", cache)
                    pending = target.name
                    camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.evidence", target))
                } catch (error: Exception) {
                    target?.delete()
                    pending = null
                    status = "No se pudo abrir una cámara"
                }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (saving) "Guardando…" else "Abrir cámara")
            }
            if (!vm.demo) OutlinedButton(enabled = !saving && !vm.offline && !vm.busy, onClick = {
                saving = true
                scope.launch {
                    try {
                        vm.retrieveEvidence(point, folder)
                        photos = evidenceFiles(folder)
                        status = "Evidencias actualizadas"
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        status = error.userMessage()
                    } finally { saving = false }
                }
            }) { Text("Consultar evidencias del servidor") }
            if (status.isNotBlank()) Text(status)
            photos.take(3).forEach { file ->
                val bitmap by produceState<Bitmap?>(null, file) {
                    value = withContext(Dispatchers.IO) { sampled(file, 480) }
                }
                val taken = file.nameWithoutExtension.substringBefore('-').toLongOrNull() ?: file.lastModified()
                Text(date(taken))
                if (!vm.demo && file.nameWithoutExtension.substringBefore('-').toLongOrNull() != null) {
                    TextButton(enabled = !saving && !vm.offline && !vm.busy, onClick = {
                        saving = true
                        scope.launch {
                            try {
                                vm.uploadEvidence(point, file)
                                status = "Evidencia enviada"
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                status = error.userMessage()
                            } finally { saving = false }
                        }
                    }) { Text("Enviar evidencia al servidor") }
                }
                bitmap?.let {
                    Image(it.asImageBitmap(), "Evidencia de $point", Modifier.fillMaxWidth().height(180.dp))
                }
            }
            if (photos.size > 3) Text("Se muestran 3 de ${photos.size} fotos.")
        }
    }
}

private fun evidenceFiles(folder: File) = folder.listFiles { _, name ->
    name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) || name.endsWith(".png", true)
}?.sortedByDescending { it.name }.orEmpty()

private fun sampled(file: File, limit: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val options = BitmapFactory.Options()
    while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize.coerceAtLeast(1) > limit * 2) {
        options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
    }
    return BitmapFactory.decodeFile(file.path, options)
}

internal fun saveEvidence(source: File, folder: File) {
    val bitmap = checkNotNull(sampled(source, 960))
    val orientation = ExifInterface(source.path)
        .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(270f); postScale(-1f, 1f) }
        }
    }
    val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    check(folder.isDirectory || folder.mkdirs())
    val ratio = (1400f / maxOf(oriented.width, oriented.height)).coerceAtMost(1f)
    val scaled = if (ratio == 1f) oriented else Bitmap.createScaledBitmap(oriented,
        (oriented.width * ratio).toInt().coerceAtLeast(1), (oriented.height * ratio).toInt().coerceAtLeast(1), true)
    val destination = File(folder, source.name)
    val temporary = File.createTempFile("evidence-", ".tmp", folder)
    try {
        temporary.outputStream().use { check(scaled.compress(Bitmap.CompressFormat.JPEG, 84, it)) }
        check(temporary.length() in 4L..2_000_000L) { "Imagen demasiado grande para compartir" }
        check(temporary.renameTo(destination))
    } finally {
        temporary.delete()
        if (scaled !== oriented) scaled.recycle()
        if (oriented !== bitmap) oriented.recycle()
        bitmap.recycle()
    }
}
