package com.mycatpal.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ImageStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val dir by lazy { File(temp.root, "images") }
    private val store by lazy { ImageStore(dir) }

    private fun stored(): File = store.newFile().apply { writeText("jpeg") }

    @Test
    fun `new files are unique jpeg files inside the images folder`() {
        val first = store.newFile()
        val second = store.newFile()

        assertTrue(dir.isDirectory)
        assertEquals(dir.canonicalFile, first.canonicalFile.parentFile)
        assertTrue(first.name.endsWith(".jpg"))
        assertNotEquals(first, second)
    }

    @Test
    fun `delete removes a stored image`() {
        val file = stored()

        store.delete(file.path)

        assertFalse(file.exists())
    }

    @Test
    fun `delete ignores no path and a missing file`() {
        store.delete(null)
        store.delete(File(dir, "gone.jpg").path)
    }

    @Test
    fun `delete never touches a file outside the images folder`() {
        val outside = temp.newFile("notes.txt")
        val sneaky = File(dir, "../notes.txt")
        dir.mkdirs()

        store.delete(outside.path)
        store.delete(sneaky.path)

        assertTrue(outside.exists())
    }

    @Test
    fun `unreferenced images are deleted and referenced ones kept`() {
        val kept = stored()
        val orphanA = stored()
        val orphanB = stored()

        val deleted = store.deleteUnreferenced(referenced = setOf(kept.path))

        assertEquals(2, deleted)
        assertTrue(kept.exists())
        assertFalse(orphanA.exists())
        assertFalse(orphanB.exists())
    }

    @Test
    fun `cleanup without any images folder deletes nothing`() {
        assertEquals(0, store.deleteUnreferenced(referenced = emptySet()))
        assertFalse(dir.exists())
    }

    @Test
    fun `cleanup keeps unreferenced images newer than the cutoff`() {
        val old = stored().apply { setLastModified(1_000_000L) }
        val fresh = stored().apply { setLastModified(3_000_000L) }

        val deleted = store.deleteUnreferenced(referenced = emptySet(), createdBefore = 2_000_000L)

        assertEquals(1, deleted)
        assertFalse(old.exists())
        assertTrue(fresh.exists())
    }
}
