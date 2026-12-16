package com.mycatpal.app.data

/** Whole-database access for backups; implemented by [BackupDao], faked in JVM tests. */
interface BackupStore {
    /** A consistent copy of every row. */
    suspend fun snapshot(): DatabaseSnapshot

    /** Replaces every row with [snapshot] atomically: on failure nothing changes. */
    suspend fun replaceAll(snapshot: DatabaseSnapshot)
}
