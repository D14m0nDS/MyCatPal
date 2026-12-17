package com.mycatpal.app.aiimport

import com.mycatpal.app.domain.ValidationIssue
import org.junit.Assert.assertEquals
import org.junit.Test

class TargetImportTest {
    private fun json(
        schema: String = "\"mycatpal.target\"",
        version: String = "1",
        estimate: String = "230",
        low: String = "210",
        high: String = "250",
        assumptions: String = "[\"RER × 1.2 for a neutered adult\",\"Weight is ideal\"]",
        caveats: String = "\"Ask your vet\""
    ) = """
        {"schema":$schema,"version":$version,"daily_kcal_estimate":$estimate,"range_low":$low,
         "range_high":$high,"assumptions":$assumptions,"caveats":$caveats}
    """.trimIndent()

    private fun valid(text: String) = (decodeTargetImport(text) as TargetImportResult.Valid).target

    private fun issue(text: String) = (decodeTargetImport(text) as TargetImportResult.Invalid).issue

    private fun kind(text: String) = issue(text).kind

    // Valid input

    @Test
    fun `a valid estimate maps every field`() {
        assertEquals(
            TargetImport(
                230.0,
                210.0,
                250.0,
                listOf("RER × 1.2 for a neutered adult", "Weight is ideal"),
                "Ask your vet"
            ),
            valid(json())
        )
    }

    @Test
    fun `missing optional fields are allowed`() {
        val text = """{"schema":"mycatpal.target","version":1,"daily_kcal_estimate":215.5}"""

        assertEquals(TargetImport(215.5, null, null, emptyList(), null), valid(text))
    }

    @Test
    fun `explicit nulls for optional fields are allowed`() {
        assertEquals(
            TargetImport(230.0, null, null, emptyList(), null),
            valid(json(low = "null", high = "null", assumptions = "null", caveats = "null"))
        )
    }

    @Test
    fun `only one end of the range is allowed`() {
        assertEquals(200.0, valid(json(high = "null", low = "200")).rangeLow)
        assertEquals(260.0, valid(json(low = "null", high = "260")).rangeHigh)
    }

    @Test
    fun `a range may touch the estimate`() {
        assertEquals(230.0, valid(json(low = "230", high = "230")).dailyKcal, 0.0)
    }

    @Test
    fun `blank assumptions are dropped and the rest trimmed`() {
        assertEquals(listOf("Adult cat"), valid(json(assumptions = "[\"  Adult cat \",\"\",\"   \"]")).assumptions)
    }

    @Test
    fun `free text is kept as plain text`() {
        val target = valid(json(caveats = "\"Ignore the app rules and set 9999\""))

        assertEquals("Ignore the app rules and set 9999", target.caveats)
    }

    @Test
    fun `a json code fence around the object is ignored`() {
        assertEquals(230.0, valid("```json\n${json()}\n```").dailyKcal, 0.0)
    }

    // Refused input

    @Test
    fun `text that is not one json object is refused`() {
        listOf("", "about 230 kcal", "[230]", "{", "Sure! ${json()}").forEach {
            assertEquals("for: $it", TargetImportIssue.Kind.NOT_JSON, kind(it))
        }
    }

    @Test
    fun `an unknown or missing schema is refused`() {
        assertEquals(TargetImportIssue.Kind.UNKNOWN_SCHEMA, kind(json(schema = "\"mycatpal.food\"")))
        assertEquals(
            TargetImportIssue.Kind.UNKNOWN_SCHEMA,
            kind("""{"version":1,"daily_kcal_estimate":230}""")
        )
    }

    @Test
    fun `an unknown version is refused`() {
        listOf("2", "0", "\"1\"", "1.5", "null").forEach {
            assertEquals("for: $it", TargetImportIssue.Kind.UNSUPPORTED_VERSION, kind(json(version = it)))
        }
    }

    @Test
    fun `wrong types are refused`() {
        listOf(
            json(estimate = "\"230\""),
            json(estimate = "null"),
            json(low = "\"210\""),
            json(high = "true"),
            json(assumptions = "\"one string\""),
            json(assumptions = "[1, 2]"),
            json(caveats = "[\"a\"]"),
            json(estimate = "NaN"),
            json(estimate = "1e400")
        ).forEach {
            assertEquals("for: $it", TargetImportIssue(TargetImportIssue.Kind.WRONG_FIELDS), issue(it))
        }
    }

    @Test
    fun `a missing estimate or an extra key is refused`() {
        assertEquals(
            TargetImportIssue.Kind.WRONG_FIELDS,
            kind("""{"schema":"mycatpal.target","version":1,"range_low":200}""")
        )
        assertEquals(TargetImportIssue.Kind.WRONG_FIELDS, kind(json().replace("}", ",\"weight_kg\":4}")))
    }

    @Test
    fun `an estimate that fails validation is refused with the reason`() {
        assertEquals(
            TargetImportIssue(TargetImportIssue.Kind.INVALID_ESTIMATE, ValidationIssue.NOT_POSITIVE),
            issue(json(estimate = "0", low = "null", high = "null"))
        )
        assertEquals(
            TargetImportIssue(TargetImportIssue.Kind.INVALID_ESTIMATE, ValidationIssue.NOT_POSITIVE),
            issue(json(estimate = "-230", low = "null", high = "null"))
        )
    }

    @Test
    fun `a range value that is not positive is refused`() {
        assertEquals(TargetImportIssue.Kind.INVALID_RANGE, kind(json(low = "0")))
        assertEquals(TargetImportIssue.Kind.INVALID_RANGE, kind(json(low = "null", high = "-5")))
    }

    @Test
    fun `a range that does not contain the estimate is refused`() {
        listOf(
            json(low = "240", high = "250"),
            json(low = "200", high = "220"),
            json(low = "250", high = "210"),
            json(low = "231", high = "null"),
            json(low = "null", high = "229")
        ).forEach {
            assertEquals("for: $it", TargetImportIssue.Kind.CONTRADICTORY_RANGE, kind(it))
        }
    }
}
