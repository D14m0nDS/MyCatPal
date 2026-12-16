package com.mycatpal.app.backup

import com.mycatpal.app.backup.BackupIssue.Kind
import com.mycatpal.app.data.CatProfileEntity
import com.mycatpal.app.data.DatabaseSnapshot
import com.mycatpal.app.data.FoodEntity
import com.mycatpal.app.data.MealEntryEntity
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonTest {
    private val today = LocalDate.of(2026, 12, 16)

    private val snapshot = DatabaseSnapshot(
        profile = CatProfileEntity(
            name = "Mia",
            birthDate = "2022-04-03",
            weightKg = 4.2,
            neutered = "YES",
            activityLevel = "NORMAL",
            notes = "Indoor",
            dailyTargetKcal = 230.5,
            targetSource = "AI_ESTIMATE",
            updatedAt = 900L
        ),
        foods = listOf(
            FoodEntity(1, "Wet food", "Brand", "G", 85.5, null, "Pouch", false, createdAt = 10, updatedAt = 20),
            FoodEntity(2, "Treats", null, "PIECE", null, null, null, false, createdAt = 30, updatedAt = 30),
            FoodEntity(5, "Old milk", null, "ML", 70.0, null, null, true, createdAt = 40, updatedAt = 50)
        ),
        entries = listOf(
            MealEntryEntity(1, "2026-12-15", 1, "Wet food old", 80.0, "G", 50.0, 40.0, 100, 100),
            MealEntryEntity(2, "2026-12-16", 5, "Old milk", 70.0, "ML", 25.0, 17.5, 200, 300),
            MealEntryEntity(7, "2026-12-16", null, "Deleted treats", 2.5, "PIECE", 3.0, 7.5, 400, 400)
        )
    )

    private val valid: BackupFileDto = snapshotToBackup(snapshot, exportedAt = 123_456L)

    private fun decode(text: String) = decodeBackup(text, today)

    private fun decode(dto: BackupFileDto) = decode(encodeBackup(dto))

    private fun issueOf(result: BackupDecodeResult): BackupIssue = (result as BackupDecodeResult.Invalid).issue

    private fun validJson() = encodeBackup(valid)

    // Round trip and format

    @Test
    fun `export then import gives back every row unchanged`() {
        val result = decode(validJson())

        val backup = (result as BackupDecodeResult.Valid).backup
        assertEquals(snapshot, backupToSnapshot(backup))
        assertEquals(123_456L, backup.exportedAt)
    }

    @Test
    fun `the file names its schema and version and uses readable units and choices`() {
        val root = Json.parseToJsonElement(validJson()).jsonObject

        assertEquals("mycatpal.backup", root.getValue("schema").jsonPrimitive.content)
        assertEquals("1", root.getValue("version").jsonPrimitive.content)
        val units = root.getValue("foods").jsonArray.map { it.jsonObject.getValue("unit").jsonPrimitive.content }
        assertEquals(listOf("g", "piece", "ml"), units)
        val profile = root.getValue("profile").jsonObject
        assertEquals("yes", profile.getValue("neutered").jsonPrimitive.content)
        assertEquals("normal", profile.getValue("activity_level").jsonPrimitive.content)
        assertEquals("ai_estimate", profile.getValue("target_source").jsonPrimitive.content)
    }

    @Test
    fun `an empty database exports and imports`() {
        val empty = DatabaseSnapshot(profile = null, foods = emptyList(), entries = emptyList())

        val result = decode(encodeBackup(snapshotToBackup(empty, exportedAt = 1L)))

        assertEquals(empty, backupToSnapshot((result as BackupDecodeResult.Valid).backup))
    }

    // Not a backup

    @Test
    fun `text that is not JSON is not a backup`() {
        assertEquals(BackupIssue(Kind.NOT_A_BACKUP), issueOf(decode("hello")))
        assertEquals(BackupIssue(Kind.NOT_A_BACKUP), issueOf(decode("")))
        assertEquals(BackupIssue(Kind.NOT_A_BACKUP), issueOf(decode("[1, 2]")))
    }

    @Test
    fun `an unknown or missing schema is refused`() {
        assertEquals(
            BackupIssue(Kind.UNKNOWN_SCHEMA),
            issueOf(decode(validJson().replace("\"mycatpal.backup\"", "\"mycatpal.food\"")))
        )
        assertEquals(BackupIssue(Kind.UNKNOWN_SCHEMA), issueOf(decode("""{"version": 1}""")))
    }

    @Test
    fun `an unknown version is refused before its content is read`() {
        assertEquals(BackupIssue(Kind.UNSUPPORTED_VERSION), issueOf(decode(valid.copy(version = 2))))
        assertEquals(
            BackupIssue(Kind.UNSUPPORTED_VERSION),
            issueOf(decode("""{"schema": "mycatpal.backup", "version": 2, "something": "else"}"""))
        )
        assertEquals(
            BackupIssue(Kind.UNSUPPORTED_VERSION),
            issueOf(decode("""{"schema": "mycatpal.backup", "version": "1"}"""))
        )
    }

    @Test
    fun `wrong value types are refused`() {
        val json = validJson()
        listOf(
            json.replace("\"energy_kcal\": 85.5", "\"energy_kcal\": \"85.5\""),
            json.replace("\"archived\": false", "\"archived\": \"false\""),
            json.replace("\"amount\": 50.0", "\"amount\": null"),
            json.replace("\"id\": 1,", "\"id\": 1.5,")
        ).forEach { text ->
            assertTrue("expected a change", text != json)
            assertEquals(BackupIssue(Kind.NOT_A_BACKUP), issueOf(decode(text)))
        }
    }

    @Test
    fun `missing or unknown keys are refused`() {
        val json = validJson()
        val missing = json.replace("\"brand\": \"Brand\",", "")
        val extra = json.replace("\"brand\": \"Brand\",", "\"brand\": \"Brand\", \"colour\": \"red\",")

        assertEquals(BackupIssue(Kind.NOT_A_BACKUP), issueOf(decode(missing)))
        assertEquals(BackupIssue(Kind.NOT_A_BACKUP), issueOf(decode(extra)))
    }

    @Test
    fun `NaN and infinity are not numbers in a backup`() {
        val json = validJson().replace("\"amount\": 50.0", "\"amount\": NaN")

        assertEquals(BackupIssue(Kind.NOT_A_BACKUP), issueOf(decode(json)))
    }

    // Foods

    private fun withFood(index: Int, change: (BackupFoodDto) -> BackupFoodDto) =
        valid.copy(foods = valid.foods.mapIndexed { i, food -> if (i == index) change(food) else food })

    @Test
    fun `invalid food values are refused with the food's position`() {
        listOf<(BackupFoodDto) -> BackupFoodDto>(
            { it.copy(name = "  ") },
            { it.copy(unit = "kg") },
            { it.copy(unit = "G") },
            { it.copy(energyKcal = 0.0) },
            { it.copy(energyKcal = -5.0) },
            { it.copy(energyKcal = 1000.0) },
            { it.copy(id = 0) }
        ).forEach { change ->
            assertEquals(
                BackupIssue(Kind.INVALID_FOOD, position = 2),
                issueOf(
                    decode(
                        withFood(1) {
                            change(it.copy(unit = "g", energyKcal = 85.0))
                        }
                    )
                )
            )
        }
    }

    @Test
    fun `unusually high but allowed food energy is accepted`() {
        val result = decode(withFood(0) { it.copy(energyKcal = 700.0) })

        assertTrue(result is BackupDecodeResult.Valid)
    }

    @Test
    fun `a repeated food id is refused`() {
        assertEquals(
            BackupIssue(Kind.INVALID_FOOD, position = 3),
            issueOf(decode(withFood(2) { it.copy(id = 1) }))
        )
    }

    // Entries

    private fun withEntry(index: Int, change: (BackupEntryDto) -> BackupEntryDto) =
        valid.copy(entries = valid.entries.mapIndexed { i, entry -> if (i == index) change(entry) else entry })

    @Test
    fun `invalid entry values are refused with the entry's position`() {
        listOf<(BackupEntryDto) -> BackupEntryDto>(
            { it.copy(foodName = "") },
            { it.copy(localDate = "16.12.2026") },
            { it.copy(localDate = "2026-12-17") },
            { it.copy(foodId = 99) },
            { it.copy(unit = "cup") },
            { it.copy(amount = 0.0, energyKcal = 0.0) },
            { it.copy(energyDensity = 0.0, energyKcal = 0.0) },
            { it.copy(unit = "g", energyDensity = 1000.0, energyKcal = 250.0) },
            { it.copy(energyKcal = 41.0) },
            // amount × density overflows to Infinity: no finite stored kcal can match it.
            { it.copy(amount = 1e308, energyKcal = 1.0) },
            { it.copy(id = -1) }
        ).forEach { change ->
            assertEquals(BackupIssue(Kind.INVALID_ENTRY, position = 2), issueOf(decode(withEntry(1, change))))
        }
    }

    @Test
    fun `an entry for today and one whose food was deleted are accepted`() {
        val result = decode(withEntry(0) { it.copy(localDate = "2026-12-16", foodId = null) })

        assertTrue(result is BackupDecodeResult.Valid)
    }

    @Test
    fun `a repeated entry id is refused`() {
        assertEquals(
            BackupIssue(Kind.INVALID_ENTRY, position = 3),
            issueOf(decode(withEntry(2) { it.copy(id = 2) }))
        )
    }

    // Profile

    private fun withProfile(change: (BackupProfileDto) -> BackupProfileDto) =
        valid.copy(profile = change(valid.profile!!))

    @Test
    fun `invalid profile values are refused`() {
        listOf<(BackupProfileDto) -> BackupProfileDto>(
            { it.copy(name = " ") },
            { it.copy(birthDate = "2027-01-01") },
            { it.copy(birthDate = "yesterday") },
            { it.copy(weightKg = 0.0) },
            { it.copy(neutered = "maybe") },
            { it.copy(activityLevel = "NORMAL") },
            { it.copy(dailyTargetKcal = -1.0) },
            { it.copy(dailyTargetKcal = null) },
            { it.copy(targetSource = null) },
            { it.copy(targetSource = "guess") }
        ).forEach { change ->
            assertEquals(BackupIssue(Kind.INVALID_PROFILE), issueOf(decode(withProfile(change))))
        }
    }

    @Test
    fun `a profile with only a name is accepted`() {
        val minimal = BackupProfileDto("Mia", null, null, null, null, null, null, null, updatedAt = 1L)

        val result = decode(valid.copy(profile = minimal))

        assertTrue(result is BackupDecodeResult.Valid)
    }
}
