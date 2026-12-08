package com.medreminder.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Profile photos live as files in the app's private storage (avatars/<profileId>.jpg), cropped to a
 * square and scaled down. Nothing leaves the phone; they are not part of the JSON backup.
 */
object AvatarPhotos {
    private const val SIZE = 512

    /** Bumped on every change so avatars on screen reload. */
    var version by mutableIntStateOf(0)
        private set

    private fun dir(context: Context) = File(context.filesDir, "avatars")
    private fun file(context: Context, id: String) = File(dir(context), "$id.jpg")

    /** Copy the picked image in: centre-crop to a square, scale to [SIZE], save as JPEG. */
    suspend fun save(context: Context, id: String, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val src = runCatching {
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val longest = maxOf(info.size.width, info.size.height)
                    if (longest > SIZE * 3) d.setTargetSampleSize(longest / (SIZE * 2))
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
        }.getOrNull() ?: return@withContext false
        val side = minOf(src.width, src.height)
        val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val out = if (side > SIZE) Bitmap.createScaledBitmap(square, SIZE, SIZE, true) else square
        dir(context).mkdirs()
        file(context, id).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        withContext(Dispatchers.Main) { version++ }
        true
    }

    suspend fun remove(context: Context, id: String) {
        withContext(Dispatchers.IO) { file(context, id).delete() }
        version++
    }

    fun has(context: Context, id: String) = file(context, id).exists()

    /** Settings → Delete all data. */
    fun clearAll(context: Context) {
        dir(context).deleteRecursively()
        version++
    }

    fun load(context: Context, id: String): ImageBitmap? =
        file(context, id).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
}

/** The saved photo for [id], or null; reloads when a photo is changed. */
@Composable
fun rememberAvatarPhoto(id: String?): ImageBitmap? {
    val context = LocalContext.current
    val v = AvatarPhotos.version
    val photo by produceState<ImageBitmap?>(null, id, v) {
        value = id?.let { withContext(Dispatchers.IO) { AvatarPhotos.load(context, it) } }
    }
    return photo
}
