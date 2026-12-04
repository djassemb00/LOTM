package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.SaveSchemaMigrations
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SaveMigrationFixtureTest {
    private fun fixture(name: String): JSONObject {
        val path = if (name == "save_v1") "/save_v1.json" else "/save_migrations/$name.json"
        val text = checkNotNull(javaClass.getResourceAsStream(path)) { "Missing fixture $path" }
            .bufferedReader().use { it.readText() }
        return JSONObject(text)
    }

    private fun assertValues(root: JSONObject, credits: Int, level: Int, day: Int) {
        assertEquals(credits, root.getInt("credits"))
        assertEquals(level, root.getInt("level"))
        assertEquals(day, root.getInt("sciCampaignDay"))
        assertEquals(SaveSchemaMigrations.CURRENT_SCHEMA, root.getInt("perfSchemaVersion"))
    }

    @Test fun fixturesCoverEachRenamingBoundary() {
        for ((name, values) in listOf("save_v1" to listOf(12345, 7, 42),
            "v2" to listOf(24680, 8, 43), "v3" to listOf(35790, 9, 44))) {
            val result = SaveSchemaMigrations.migrate(fixture(name))
            assertFalse(result.downgradeBlocked)
            assertValues(result.root, values[0], values[1], values[2])
        }
    }

    @Test fun canonicalValuesWinOverLegacyAliases() {
        val result = SaveSchemaMigrations.migrate(fixture("conflicting_v1"))
        assertValues(result.root, 45678, 10, 45)
    }

    @Test fun currentFixtureNeedsNoVersionSteps() {
        val result = SaveSchemaMigrations.migrate(fixture("current_v20"))
        assertValues(result.root, 56789, 11, 46)
        assertEquals("AR", result.root.getString("lang"))
        assertTrue(result.steps.isEmpty())
        assertTrue(result.droppedKeys.isEmpty())
    }

    @Test fun acceptedFixturesAreIdempotentAndInputObjectsUnchanged() {
        for (name in listOf("save_v1", "v2", "v3", "conflicting_v1", "current_v20")) {
            val input = fixture(name)
            val before = input.toString()
            val first = SaveSchemaMigrations.migrate(input)
            assertEquals(before, input.toString())
            val second = SaveSchemaMigrations.migrate(first.root)
            assertTrue(first.root.similar(second.root))
            assertTrue(second.steps.isEmpty())
            assertTrue(second.droppedKeys.isEmpty())
        }
    }

    @Test fun futureFixtureIsBlockedWithoutDroppingUnknownPayload() {
        val input = fixture("future_v99")
        val result = SaveSchemaMigrations.migrate(input)
        assertTrue(result.downgradeBlocked)
        assertEquals(99, result.root.getInt("perfSchemaVersion"))
        assertTrue(result.root.similar(input))
        assertTrue(result.root.getJSONObject("futureUnknownField").getBoolean("doNotDrop"))
        assertTrue(result.steps.isEmpty())
        assertTrue(result.droppedKeys.isEmpty())
    }
}
