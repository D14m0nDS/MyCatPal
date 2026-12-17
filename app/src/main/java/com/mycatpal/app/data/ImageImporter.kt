package com.mycatpal.app.data

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import com.mycatpal.app.domain.ImageSize
import com.mycatpal.app.domain.targetImageSize
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Copies a picked image into app-private storage; fails with [IOException]. */
fun interface ImageImporter {
    /** Returns the path of the new stored image. */
    suspend fun import(uri: String): String
}

/**
 * Decodes the picked image already scaled to [targetImageSize] (EXIF rotation applied by
 * [ImageDecoder]) and stores it as JPEG in [store] (SPEC §8).
 */
// The KTX forms (`toUri`, `createBitmap`) need core-ktx, which is only a transitive dependency here.
@SuppressLint("UseKtx")
class AndroidImageImporter(private val resolver: ContentResolver, private val store: ImageStore) : ImageImporter {
    override suspend fun import(uri: String): String = withContext(Dispatchers.IO) {
        val source = ImageDecoder.createSource(resolver, Uri.parse(uri))
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val target = targetImageSize(ImageSize(info.size.width, info.size.height))
            decoder.setTargetSize(target.width, target.height)
            // Software pixels: a hardware bitmap cannot be drawn on a canvas for the steps below.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val bitmap = if (decoded.hasAlpha()) onWhite(decoded) else decoded
        val file = store.newFile()
        try {
            val written = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            if (!written) throw IOException("Could not encode the image as JPEG")
        } catch (e: IOException) {
            file.delete()
            throw e
        }
        file.path
    }

    /** JPEG has no transparency; without this, transparent areas would turn black. */
    private fun onWhite(bitmap: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(result).apply {
            drawColor(Color.WHITE)
            drawBitmap(bitmap, 0f, 0f, null)
        }
        return result
    }

    private companion object {
        const val JPEG_QUALITY = 85
    }
}
