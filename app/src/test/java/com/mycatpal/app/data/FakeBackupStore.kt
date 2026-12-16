package com.mycatpal.app.data

/** In-memory [BackupStore] for JVM tests. */
class FakeBackupStore(var stored: DatabaseSnapshot = DatabaseSnapshot(null, emptyList(), emptyList())) : BackupStore {
    var replaceCount = 0
        private set

    override suspend fun snapshot(): DatabaseSnapshot = stored

    override suspend fun replaceAll(snapshot: DatabaseSnapshot) {
        replaceCount++
        stored = snapshot
    }
}
