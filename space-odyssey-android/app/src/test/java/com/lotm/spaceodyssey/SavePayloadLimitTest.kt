package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SavePayloadLimitTest {
    private fun rejected(text: String) {
        try { SavePayloadInput.parseObject(text); fail("Expected input rejection") }
        catch (_: MalformedSavePayloadException) { }
    }
    private fun nested(depth: Int) = "{\"a\":".repeat(depth) + "0" + "}".repeat(depth)

    @Test fun exactAsciiByteLimitIsAcceptedAndNextByteRejected() {
        val prefix = "{\"a\":\""
        val suffix = "\"}"
        val exact = prefix + "x".repeat(SaveSizeCap.MAX_BYTES - prefix.length - suffix.length) + suffix
        assertEquals(SaveSizeCap.MAX_BYTES, exact.toByteArray(Charsets.UTF_8).size)
        assertTrue(SavePayloadInput.parseObject(exact).has("a"))
        rejected(exact + " ")
    }

    @Test fun multibyteTextUsesUtf8BytesNotCharacterCount() {
        val text = "{\"a\":\"" + "ع".repeat(SaveSizeCap.MAX_BYTES / 2) + "\"}"
        assertTrue(text.length < SaveSizeCap.MAX_BYTES)
        assertTrue(text.toByteArray(Charsets.UTF_8).size > SaveSizeCap.MAX_BYTES)
        rejected(text)
    }

    @Test fun maximumDepthIsInclusiveAndNextContainerRejected() {
        assertTrue(SavePayloadInput.parseObject(nested(SavePayloadInput.MAX_DEPTH)).has("a"))
        rejected(nested(SavePayloadInput.MAX_DEPTH + 1))
        rejected("{\"a\":" + "[".repeat(SavePayloadInput.MAX_DEPTH) + "0" + "]".repeat(SavePayloadInput.MAX_DEPTH) + "}")
    }

    @Test fun quotedBracketsEscapesAndSingleQuoteSyntaxDoNotInflateDepth() {
        val value = "{[\\\"".repeat(100)
        val json = JSONObject().put("text", value).toString()
        assertEquals(value, SavePayloadInput.parseObject(json).getString("text"))
        assertEquals("[{}]", SavePayloadInput.parseObject("{'text':'[{}]'}").getString("text"))
    }

    @Test fun rejectedDeepInputDoesNotMutateLoaderStateOrConsumeRecovery() {
        val e = GameEngine(soundEngine = null).apply { language = Language.EN }
        e.pushAutoSaveHistory("قبل", "Before")
        val before = e.player.credits
        val migrationCount = e.player.saveSchema.migrationsRun
        val raw = nested(SavePayloadInput.MAX_DEPTH + 1)
        try { SaveManager.deserializeState(raw, e); fail("Expected rejection") }
        catch (_: MalformedSavePayloadException) { }
        e.slotPayloadSource = { SaveIntegrity.sign(raw) }
        assertTrue(e.rollbackToAutoSave().contains("input limit exceeded"))
        assertEquals(before, e.player.credits)
        assertEquals(migrationCount, e.player.saveSchema.migrationsRun)
        assertFalse(e.player.autoSaveHistory.last().restored)
    }
}
