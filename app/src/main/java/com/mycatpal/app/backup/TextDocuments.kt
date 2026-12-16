package com.mycatpal.app.backup

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads and writes whole text documents picked by the user; fails with [IOException]. */
interface TextDocuments {
    suspend fun read(uri: String): String

    suspend fun write(uri: String, text: String)
}

/** [TextDocuments] over the system file picker's content URIs (UTF-8). */
// `String.toUri()` needs core-ktx, which is only a transitive dependency here; `Uri.parse` is equivalent.
@SuppressLint("UseKtx")
class ContentResolverDocuments(private val resolver: ContentResolver) : TextDocuments {
    override suspend fun read(uri: String): String = withContext(Dispatchers.IO) {
        val stream = resolver.openInputStream(Uri.parse(uri)) ?: throw IOException("Cannot open $uri")
        stream.use {
            val bytes = it.readNBytes(MAX_BYTES + 1)
            if (bytes.size > MAX_BYTES) throw IOException("File is larger than $MAX_BYTES bytes")
            bytes.toString(Charsets.UTF_8)
        }
    }

    override suspend fun write(uri: String, text: String) = withContext(Dispatchers.IO) {
        // "wt" truncates, so a shorter backup never leaves old bytes at the end of the file.
        val stream = resolver.openOutputStream(Uri.parse(uri), "wt") ?: throw IOException("Cannot open $uri")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    private companion object {
        /** Far above any real backup of one cat; protects against picking a huge file by mistake. */
        const val MAX_BYTES = 20 * 1024 * 1024
    }
}
