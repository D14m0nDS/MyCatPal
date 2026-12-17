package com.mycatpal.app.data

import java.io.File
import java.util.UUID

/**
 * Packaging images in one app-private folder (SPEC §8). Only paths inside [dir] are ever deleted,
 * so a stray path in the database can never remove another file.
 */
class ImageStore(private val dir: File) {
    /** A new, not yet existing file for one image. */
    fun newFile(): File {
        dir.mkdirs()
        return File(dir, "${UUID.randomUUID()}.jpg")
    }

    /** Deletes the image at [path] if it is one of ours; anything else is left alone. */
    fun delete(path: String?) {
        val file = path?.let(::File) ?: return
        if (isInside(file)) file.delete()
    }

    /**
     * Deletes every image whose path is not in [referenced] and that was written before
     * [createdBefore] (epoch ms), so a pick being stored while the cleanup runs is never lost.
     * Returns how many were deleted.
     */
    fun deleteUnreferenced(referenced: Set<String>, createdBefore: Long = Long.MAX_VALUE): Int {
        val keep = referenced.mapTo(mutableSetOf()) { File(it).canonicalFile }
        val files = dir.listFiles { file -> file.isFile && file.lastModified() < createdBefore } ?: return 0
        return files.count { it.canonicalFile !in keep && it.delete() }
    }

    private fun isInside(file: File) = file.canonicalFile.parentFile == dir.canonicalFile
}
