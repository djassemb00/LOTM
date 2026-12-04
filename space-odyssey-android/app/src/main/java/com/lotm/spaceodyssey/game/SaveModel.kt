package com.lotm.spaceodyssey.game

import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * §8 — Save integrity, atomic writes, schema migration, validation, slots,
 * backup diff, round-trip stability, cloud merge, day math and size caps.
 *
 * Pure Kotlin + org.json: no Android imports, so every rule below is a plain
 * JVM unit test (see SaveTest). SaveManager and GameEngine are the only
 * callers; nothing here touches SharedPreferences or the filesystem directly.
 */

// ---------------------------------------------------------------------------
// Integrity: signed envelopes (#732, #733, #800)
// ---------------------------------------------------------------------------

/**
 * A save payload wrapped in a signed envelope:
 * `{"v":1,"sha256":"…","crc32":…,"ironman":bool,"payload":"…"}`.
 *
 * Historical API names say "sign", but SHA-256 and CRC32 here are UNKEYED checksums.
 * They detect corruption or edits only when the envelope is not recomputed. Anyone
 * able to rewrite the file can recompute both, and legacy raw JSON is accepted.
 * This is neither authentication nor encryption nor an anti-cheat boundary. The
 * ironman flag is metadata, not a server-verified competitive integrity guarantee.
 */
object SaveIntegrity {

    const val ENVELOPE_SCHEMA = 1

    fun sha256Hex(payload: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    fun crc32(payload: String): Long {
        val crc = CRC32()
        crc.update(payload.toByteArray(StandardCharsets.UTF_8))
        return crc.value
    }

    /** Wraps [payload] with unkeyed checksums; legacy method name retained for compatibility. */
    fun sign(payload: String, ironman: Boolean = false): String {
        val env = JSONObject()
        env.put("v", ENVELOPE_SCHEMA)
        env.put("sha256", sha256Hex(payload))
        env.put("crc32", crc32(payload))
        env.put("ironman", ironman)
        env.put("payload", payload)
        return env.toString()
    }

    sealed class VerifyResult {
        data class Ok(val payload: String, val ironman: Boolean) : VerifyResult()

        /** Pre-§8 save: raw JSON with no envelope. Accepted, but unsigned. */
        data class LegacyUnsigned(val payload: String) : VerifyResult()

        data class Tampered(val reason: String) : VerifyResult()
        data class Malformed(val reason: String) : VerifyResult()
    }

    // A UTF-8 payload can expand up to sixfold when JSON-escaped, plus metadata.
    const val MAX_ENVELOPE_BYTES = SaveSizeCap.MAX_BYTES * 6 + 4096

    fun verify(raw: String): VerifyResult {
        val obj = try {
            SavePayloadInput.parseObject(raw, MAX_ENVELOPE_BYTES)
        } catch (_: MalformedSavePayloadException) {
            return VerifyResult.Malformed("unreadable or oversized/deep save object")
        }
        val trimmed = raw.trim()
        if (obj.has("sha256") != obj.has("payload")) {
            return VerifyResult.Malformed("incomplete checksum envelope")
        }
        if (!obj.has("sha256") && !obj.has("payload")) {
            // A raw save from before envelopes existed: no signature to check.
            return VerifyResult.LegacyUnsigned(trimmed)
        }
        fun integerField(key: String, min: Long, max: Long): Long? {
            val rawValue = obj.opt(key) as? Number ?: return null
            val value = rawValue.toDouble()
            if (!value.isFinite() || value < min.toDouble() || value > max.toDouble() ||
                value != kotlin.math.floor(value)) return null
            return value.toLong()
        }
        if (integerField("v", ENVELOPE_SCHEMA.toLong(), ENVELOPE_SCHEMA.toLong()) == null) {
            return VerifyResult.Malformed("unsupported or invalid envelope version")
        }
        val payload = obj.opt("payload") as? String
            ?: return VerifyResult.Malformed("payload must be text")
        val expected = obj.opt("sha256") as? String
            ?: return VerifyResult.Malformed("sha256 must be text")
        if (expected.length != 64 || expected.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) {
            return VerifyResult.Malformed("invalid sha256 format")
        }
        if (obj.has("ironman") && obj.opt("ironman") !is Boolean) {
            return VerifyResult.Malformed("ironman must be boolean")
        }
        // CRC remains optional for older SHA-only envelopes, but a present value
        // must be a real unsigned 32-bit integer, not coercible text or a sentinel.
        val crcExpected = if (obj.has("crc32")) {
            integerField("crc32", 0L, 0xffff_ffffL)
                ?: return VerifyResult.Malformed("invalid crc32 value")
        } else null
        if (!sha256Hex(payload).equals(expected, ignoreCase = true)) {
            return VerifyResult.Tampered("sha256 mismatch")
        }
        if (crcExpected != null && crc32(payload) != crcExpected) {
            return VerifyResult.Tampered("crc32 mismatch")
        }
        return VerifyResult.Ok(payload, obj.opt("ironman") as? Boolean ?: false)
    }

    /**
     * Deflater + pure-Kotlin Base64 (#710): nested payload copies (slots,
     * auto-saves, restore points, cloud) stay small inside the save file.
     * `java.util.Base64` needs API 26 and minSdk is 24, hence the hand-rolled
     * codec below.
     */
    fun compressToText(payload: String): String {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(payload.toByteArray(StandardCharsets.UTF_8))
        deflater.finish()
        val buf = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            out.write(buf, 0, n)
        }
        deflater.end()
        return Base64.encode(out.toByteArray())
    }

    // Allow modest deflate framing/incompressible-data overhead above the raw cap.
    const val MAX_COMPRESSED_BYTES = SaveSizeCap.MAX_BYTES + 65_536
    const val MAX_ENCODED_CHARS = ((MAX_COMPRESSED_BYTES + 2) / 3) * 4

    fun decompressFromText(text: String): String? {
        // Check before Base64 filtering/decoding allocations; whitespace counts too.
        if (text.length > MAX_ENCODED_CHARS) return null
        val bytes = try {
            Base64.decode(text)
        } catch (e: Exception) {
            return null
        }
        if (bytes.size > MAX_COMPRESSED_BYTES) return null
        val inflater = Inflater()
        inflater.setInput(bytes)
        val buf = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        return try {
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && !inflater.finished()) return null
                if (n > SaveSizeCap.MAX_BYTES - out.size()) return null
                out.write(buf, 0, n)
            }
            // Exactly one stream, not a valid prefix hiding trailing bytes/streams.
            if (inflater.remaining != 0) return null
            out.toString(StandardCharsets.UTF_8.name())
        } catch (e: Exception) {
            null
        } finally {
            inflater.end()
        }
    }
}

/** Minimal Base64 (RFC 4648, padded) — see [SaveIntegrity.compressToText]. */
internal object Base64 {
    private const val ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { i, c -> this[c.code] = i }
    }

    fun encode(data: ByteArray): String {
        val sb = StringBuilder((data.size + 2) / 3 * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
            sb.append(ALPHABET[b0 ushr 2])
            sb.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            sb.append(if (i + 1 < data.size) ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            sb.append(if (i + 2 < data.size) ALPHABET[b2 and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    fun decode(text: String): ByteArray {
        val clean = text.filter { it != '\n' && it != '\r' && it != ' ' }
        require(clean.length % 4 == 0) { "base64 length" }
        require(clean.all { it.code < DECODE.size && (it == '=' || DECODE[it.code] >= 0) }) { "base64 alphabet" }
        val out = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < clean.length) {
            val c0 = DECODE[clean[i].code]
            val c1 = DECODE[clean[i + 1].code]
            val pad2 = clean[i + 2] == '='
            val pad3 = clean[i + 3] == '='
            val c2 = if (pad2) 0 else DECODE[clean[i + 2].code]
            val c3 = if (pad3) 0 else DECODE[clean[i + 3].code]
            require(!pad2 || pad3) { "base64 padding order" }
            require((!pad2 && !pad3) || i + 4 == clean.length) { "base64 padding must be final" }
            require(!pad2 || (c1 and 0x0F) == 0) { "base64 nonzero pad bits" }
            require(pad2 || !pad3 || (c2 and 0x03) == 0) { "base64 nonzero pad bits" }
            require(c0 >= 0 && c1 >= 0 && c2 >= 0 && c3 >= 0) { "base64 alphabet" }
            out.write((c0 shl 2) or (c1 ushr 4))
            if (!pad2) out.write(((c1 and 0x0F) shl 4) or (c2 ushr 2))
            if (!pad3) out.write(((c2 and 0x03) shl 6) or c3)
            i += 4
        }
        return out.toByteArray()
    }
}

/**
 * Copy of [input] that never mutates the caller's object. A plain
 * `JSONObject(input.toString())` throws on a non-finite double (a `1e999` in
 * the file parses to Infinity, and org.json refuses to print it back), so on
 * that failure the copy falls back to key-by-key with non-finite values
 * repaired to 0.0 — which is the repair the validator would apply anyway.
 */
internal fun JSONObject.copyForSaveProcessing(): JSONObject {
    return try {
        JSONObject(toString())
    } catch (e: Exception) {
        val copy = JSONObject()
        val keys = keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = opt(k)
            if (v is Double && !v.isFinite()) copy.put(k, 0.0) else copy.put(k, v)
        }
        copy
    }
}

// ---------------------------------------------------------------------------
// Atomic writes: write-then-rename (#713, #714)
// ---------------------------------------------------------------------------

/**
 * Write-then-rename over a plain string map (the SharedPreferences stand-in).
 *
 * The tmp copy is written first, then the real key, then the tmp is removed.
 * A crash after the tmp write leaves the previous good value untouched — the
 * exact failure a single direct write suffers (#713). [CrashPoint] exists so
 * tests can prove the invariant at each interruption point.
 */
object AtomicSaveStore {

    const val TMP_SUFFIX = ".tmp"

    enum class CrashPoint { NONE, AFTER_TMP_WRITE, AFTER_RENAME }

    sealed class CommitResult {
        object Committed : CommitResult()
        data class Crashed(val point: CrashPoint) : CommitResult()
    }

    fun commit(
        store: MutableMap<String, String>,
        key: String,
        value: String,
        crashPoint: CrashPoint = CrashPoint.NONE
    ): CommitResult {
        val tmpKey = key + TMP_SUFFIX
        store[tmpKey] = value
        if (crashPoint == CrashPoint.AFTER_TMP_WRITE) return CommitResult.Crashed(crashPoint)
        store[key] = store[tmpKey]!!
        if (crashPoint == CrashPoint.AFTER_RENAME) return CommitResult.Crashed(crashPoint)
        store.remove(tmpKey)
        return CommitResult.Committed
    }

    /** The committed value; a leftover tmp is never mistaken for it. */
    fun read(store: Map<String, String>, key: String): String? = store[key]

    /** Recovery candidate when the main value is unreadable (#718). */
    fun readTmp(store: Map<String, String>, key: String): String? = store[key + TMP_SUFFIX]
}

// ---------------------------------------------------------------------------
// Schema migration ladder (#719, #720, #762, #786)
// ---------------------------------------------------------------------------

/**
 * Real field rewrites between save schema versions, instead of a counter
 * that pretends to migrate (#720). Each step is a concrete transformation on
 * the JSON; unknown keys are dropped and counted (#762); a save from a NEWER
 * schema is refused rather than silently mangled (#786).
 */
/** Explicit pre-mutation refusal, distinct from a failure during deserialization. */
class MalformedSavePayloadException : IllegalArgumentException("Save payload is not a JSON object")

/** Structural parse only; no authenticity, all-field validation or mutation rollback. */
object SavePayloadInput {
    const val MAX_DEPTH = 64

    fun parseObject(payload: String, maxBytes: Int = SaveSizeCap.MAX_BYTES): JSONObject {
        // UTF-16 length is a cheap allocation-free lower bound for valid UTF-8 text.
        if (payload.length > maxBytes ||
            payload.toByteArray(StandardCharsets.UTF_8).size > maxBytes) {
            throw MalformedSavePayloadException()
        }
        var depth = 0
        var quoted = false
        var quote = '"'
        var escaped = false
        for (c in payload) {
            if (quoted) {
                if (escaped) escaped = false
                else if (c == '\\') escaped = true
                else if (c == quote) quoted = false
            } else when (c) {
                '"', '\'' -> { quoted = true; quote = c } // org.json accepts single quotes too.
                '{', '[' -> {
                    depth++
                    if (depth > MAX_DEPTH) throw MalformedSavePayloadException()
                }
                '}', ']' -> {
                    depth--
                    if (depth < 0) throw MalformedSavePayloadException()
                } // Matching container types remains the parser's job.
            }
        }
        return try {
            JSONObject(payload)
        } catch (_: org.json.JSONException) {
            throw MalformedSavePayloadException()
        }
    }
}

class UnsupportedSaveSchemaException : IllegalArgumentException("Save schema is newer than this app")

object SaveSchemaMigrations {

    const val CURRENT_SCHEMA = 20

    data class MigrationOutcome(
        val root: JSONObject,
        val fromVersion: Int,
        val toVersion: Int,
        val steps: List<String>,
        val droppedKeys: List<String>,
        val downgradeBlocked: Boolean
    )

    fun migrate(input: JSONObject): MigrationOutcome {
        // Copy: the caller's object is never mutated.
        val root = input.copyForSaveProcessing()
        val fromVersion = if (root.has("perfSchemaVersion")) {
            root.optInt("perfSchemaVersion", CURRENT_SCHEMA)
        } else {
            1
        }
        if (fromVersion > CURRENT_SCHEMA) {
            return MigrationOutcome(root, fromVersion, CURRENT_SCHEMA, emptyList(), emptyList(), true)
        }
        // Record every schema edge, including versions with no payload-field
        // rewrite. Advancing 14→20 is six explicit checkpoints, not one vague
        // assignment of the latest version number.
        val steps = (fromVersion until CURRENT_SCHEMA)
            .map { version -> "schema v$version→v${version + 1}" }
            .toMutableList()
        if (fromVersion < 2 && root.has("cr") && !root.has("credits")) {
            root.put("credits", root.optInt("cr", 0))
            root.remove("cr")
            steps += "v1→v2: renamed cr→credits"
        }
        if (fromVersion < 3 && root.has("lvl") && !root.has("level")) {
            root.put("level", root.optInt("lvl", 1))
            root.remove("lvl")
            steps += "v2→v3: renamed lvl→level"
        }
        if (fromVersion < 4 && root.has("day") && !root.has("sciCampaignDay")) {
            root.put("sciCampaignDay", root.optInt("day", 1))
            root.remove("day")
            steps += "v3→v4: renamed day→sciCampaignDay"
        }
        val dropped = mutableListOf<String>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (!SaveKeyRegistry.isKnown(k)) dropped += k
        }
        dropped.forEach { root.remove(it) }
        if (dropped.isNotEmpty()) {
            steps += "dropped ${dropped.size} unknown key(s): ${dropped.joinToString(",")}"
        }
        if (fromVersion < CURRENT_SCHEMA) {
            root.put("perfSchemaVersion", CURRENT_SCHEMA)
        }
        return MigrationOutcome(root, fromVersion, CURRENT_SCHEMA, steps, dropped, false)
    }
}

// ---------------------------------------------------------------------------
// Validation: value ranges, repairs, correlations (#723, #725, #777, #779)
// ---------------------------------------------------------------------------

object SaveValidator {

    data class Repair(val field: String, val oldValue: String, val newValue: String)

    data class ValidationReport(
        val root: JSONObject,
        val repairs: List<Repair>,
        val ok: Boolean
    )

    data class CorrelationIssue(val field: String, val detail: String)

    /**
     * Clamps out-of-range scalars back into the legal domain and reports every
     * repair (#723, #763). Non-finite doubles (a `1e999` in the file parses
     * to Infinity) are repaired to the field's floor.
     */
    fun validateAndRepair(input: JSONObject): ValidationReport {
        val root = input.copyForSaveProcessing()
        val repairs = mutableListOf<Repair>()

        fun clampLong(field: String, min: Long) {
            if (!root.has(field)) return
            val old = root.optLong(field, Long.MIN_VALUE)
            if (old < min) {
                root.put(field, min)
                repairs += Repair(field, old.toString(), min.toString())
            }
        }

        fun repairFinite(field: String, floor: Double) {
            if (!root.has(field)) return
            val old = root.optDouble(field, Double.NaN)
            if (!old.isFinite() || old < floor) {
                root.put(field, floor)
                repairs += Repair(field, old.toString(), floor.toString())
            }
        }

        fun repairPosition(field: String) {
            if (!root.has(field)) return
            val old = root.optDouble(field, Double.NaN)
            if (!old.isFinite()) {
                root.put(field, 0.0)
                repairs += Repair(field, old.toString(), "0.0")
            }
        }

        clampLong("credits", 0)
        clampLong("level", 1)
        clampLong("xp", 0)
        clampLong("missiles", 0)
        clampLong("sciCampaignDay", 1)
        clampLong("totalLy", 0)
        repairFinite("hull", 0.0)
        repairFinite("shield", 0.0)
        repairFinite("fuel", 0.0)
        repairFinite("fsdSupercharge", 0.0)
        repairPosition("px")
        repairPosition("py")
        repairPosition("pz")
        repairPosition("gx")
        repairPosition("gy")
        repairPosition("gz")

        return ValidationReport(root, repairs, repairs.isEmpty())
    }

    /**
     * Cross-field consistency (#777): a wingman with a level but no owner, or
     * a system index outside the generated galaxy, means the save disagrees
     * with itself even though every individual value is in range.
     */
    fun validateCorrelations(root: JSONObject, systemsCount: Int): List<CorrelationIssue> {
        val issues = mutableListOf<CorrelationIssue>()
        val wingmanLevel = root.optInt("wingmanLevel", 0)
        if (!root.optBoolean("wingmanOwned", false) && wingmanLevel > 0) {
            issues += CorrelationIssue(
                "wingmanLevel",
                "wingman level $wingmanLevel without ownership"
            )
        }
        val sysIndex = root.optInt("sysIndex", 0)
        if (systemsCount > 0 && sysIndex !in 0 until systemsCount) {
            issues += CorrelationIssue(
                "sysIndex",
                "index $sysIndex outside 0..${systemsCount - 1}"
            )
        }
        return issues
    }

    /** Cargo over capacity after a hull change (#779). */
    fun checkCargoCapacity(cargoTotal: Int, capacity: Int): CorrelationIssue? =
        if (cargoTotal > capacity) {
            CorrelationIssue("cargo", "carrying $cargoTotal > capacity $capacity")
        } else {
            null
        }
}

// ---------------------------------------------------------------------------
// Slots (#701–#704)
// ---------------------------------------------------------------------------

/** A real on-disk slot descriptor: size and checksum come from the payload. */
data class SlotDescriptor(
    val index: Int,
    val used: Boolean,
    val day: Int,
    val credits: Int,
    val level: Int,
    val sizeBytes: Int,
    val savedAtEpochSec: Long,
    val checksum: String
) {
    val sizeKb: Int get() = (sizeBytes + 1023) / 1024
}

data class SlotReport(val slots: List<SlotDescriptor>) {
    val usedCount: Int get() = slots.count { it.used }
    val freeCount: Int get() = slots.size - usedCount
    val totalBytes: Int get() = slots.sumOf { it.sizeBytes }
}

object SlotDescriptors {

    fun describe(
        index: Int,
        used: Boolean,
        day: Int,
        credits: Int,
        level: Int,
        payload: String,
        savedAtEpochSec: Long
    ): SlotDescriptor = SlotDescriptor(
        index = index,
        used = used,
        day = day,
        credits = credits,
        level = level,
        sizeBytes = payload.toByteArray(StandardCharsets.UTF_8).size,
        savedAtEpochSec = savedAtEpochSec,
        checksum = SaveIntegrity.sha256Hex(payload).take(12)
    )

    fun report(slots: List<SlotDescriptor>): SlotReport = SlotReport(slots)
}

// ---------------------------------------------------------------------------
// Backup diff + changelog (#764, #765)
// ---------------------------------------------------------------------------

object BackupDiff {

    data class Change(val key: String, val oldValue: String?, val newValue: String?)

    /** Field-level diff between two save payloads (top-level keys). */
    fun diff(oldRoot: JSONObject, newRoot: JSONObject): List<Change> {
        val changes = mutableListOf<Change>()
        val keys = sortedSetOf<String>()
        val oldKeys = oldRoot.keys()
        while (oldKeys.hasNext()) keys += oldKeys.next()
        val newKeys = newRoot.keys()
        while (newKeys.hasNext()) keys += newKeys.next()
        for (k in keys) {
            val oldV = if (oldRoot.has(k)) oldRoot.opt(k)?.toString() else null
            val newV = if (newRoot.has(k)) newRoot.opt(k)?.toString() else null
            if (oldV != newV) changes += Change(k, oldV, newV)
        }
        return changes
    }

    fun changelog(changes: List<Change>, maxLines: Int = 20): List<String> =
        changes.take(maxLines).map { c ->
            when {
                c.oldValue == null -> "+ ${c.key} = ${c.newValue}"
                c.newValue == null -> "- ${c.key} (was ${c.oldValue})"
                else -> "~ ${c.key}: ${c.oldValue} → ${c.newValue}"
            }
        }
}

// ---------------------------------------------------------------------------
// Round-trip stability (#768)
// ---------------------------------------------------------------------------

object RoundTrip {

    /**
     * Canonical JSON: object keys sorted recursively. `JSONObject` does not
     * guarantee key order, so byte-stability across a save→load→save cycle
     * can only be judged on the canonical form.
     */
    fun canonical(json: String): String = canonicalValue(JSONObject(json)).toString()

    fun canonicalValue(value: Any?): Any? = when (value) {
        is JSONObject -> {
            val sorted = JSONObject()
            val keys = value.keys()
            val list = mutableListOf<String>()
            while (keys.hasNext()) list += keys.next()
            for (k in list.sorted()) sorted.put(k, canonicalValue(value.opt(k)))
            sorted
        }
        is JSONArray -> {
            val arr = JSONArray()
            for (i in 0 until value.length()) arr.put(canonicalValue(value.opt(i)))
            arr
        }
        else -> value
    }

    fun isStable(first: String, second: String): Boolean = canonical(first) == canonical(second)
}

// ---------------------------------------------------------------------------
// Cloud conflict merge (#744, #745)
// ---------------------------------------------------------------------------

object CloudMerge {

    data class Conflict(
        val key: String,
        val localValue: String?,
        val remoteValue: String?,
        val winner: String
    )

    data class MergeOutcome(
        val merged: JSONObject,
        val conflicts: List<Conflict>,
        val remoteWon: Boolean
    )

    /**
     * Per-top-level-key last-writer-wins: the side with the newer timestamp
     * wins each differing key; equal timestamps keep local and record a tie.
     * Every disagreement is reported — a merge that hides conflicts is just
     * silent data loss with better branding.
     */
    fun merge(
        local: JSONObject,
        remote: JSONObject,
        localTs: Long,
        remoteTs: Long
    ): MergeOutcome {
        val merged = local.copyForSaveProcessing()
        val conflicts = mutableListOf<Conflict>()
        val remoteNewer = remoteTs > localTs
        val keys = sortedSetOf<String>()
        val localKeys = local.keys()
        while (localKeys.hasNext()) keys += localKeys.next()
        val remoteKeys = remote.keys()
        while (remoteKeys.hasNext()) keys += remoteKeys.next()
        for (k in keys) {
            val lv = if (local.has(k)) local.opt(k)?.toString() else null
            val rv = if (remote.has(k)) remote.opt(k)?.toString() else null
            if (lv == rv) continue
            if (remoteNewer) {
                if (rv == null) merged.remove(k) else merged.put(k, remote.opt(k))
                conflicts += Conflict(k, lv, rv, "remote")
            } else {
                conflicts += Conflict(k, lv, rv, if (remoteTs == localTs) "local-tie" else "local")
            }
        }
        return MergeOutcome(merged, conflicts, remoteNewer)
    }
}

// ---------------------------------------------------------------------------
// Timezone-safe day math (#798)
// ---------------------------------------------------------------------------

/**
 * Campaign-day arithmetic in UTC only. `Calendar`/`SimpleDateFormat` would
 * make the same instant a different "day" depending on the device zone;
 * floor-division on epoch seconds cannot.
 */
object DayMath {

    const val SECONDS_PER_DAY = 86_400L

    /** UTC day number for an epoch second (day 0 = 1970-01-01 UTC). */
    fun dayOfEpoch(epochSec: Long): Long = Math.floorDiv(epochSec, SECONDS_PER_DAY)

    fun epochOfDay(day: Long): Long = day * SECONDS_PER_DAY

    fun daysBetween(earlierSec: Long, laterSec: Long): Long =
        dayOfEpoch(laterSec) - dayOfEpoch(earlierSec)

    /** 1-based campaign day for an epoch second, given the epoch of day 1. */
    fun campaignDayOfEpoch(epochSec: Long, epochOfDayOne: Long): Long =
        dayOfEpoch(epochSec - epochOfDayOne) + 1
}

// ---------------------------------------------------------------------------
// Save-size cap (#746, #747)
// ---------------------------------------------------------------------------

object SaveSizeCap {

    const val WARN_BYTES = 512 * 1024
    const val MAX_BYTES = 2 * 1024 * 1024

    enum class Verdict { OK, WARN, REJECT }

    fun check(bytes: Int): Verdict = when {
        bytes > MAX_BYTES -> Verdict.REJECT
        bytes > WARN_BYTES -> Verdict.WARN
        else -> Verdict.OK
    }

    fun estimateBytes(root: JSONObject): Int =
        root.toString().toByteArray(StandardCharsets.UTF_8).size
}

// ---------------------------------------------------------------------------
// Key registry + schema doc (#772, #773, #774, #795)
// ---------------------------------------------------------------------------

/**
 * Every top-level key [SaveManager.serializeState] writes, extracted from the
 * serializer itself. The migration ladder drops anything not in this set
 * (#762), and the reflective test proves a real save contains no unregistered
 * key — so a typo'd `put` key fails the build instead of silently vanishing
 * on the next load (#794, #795).
 */
object SaveKeyRegistry {

    val KNOWN_TOP_LEVEL_KEYS: Set<String> = setOf(
        "aceRelationshipScore",
        "afmuCharges",
        "alienLexiconWords",
        "armorComposite",
        "assist",
        "auctions",
        "audAi",
        "audAirlocks",
        "audAmb",
        "audBpm",
        "audClamps",
        "audCreaks",
        "audCreaksOn",
        "audDoppler",
        "audDynRange",
        "audEngineChanges",
        "audHeatSinks",
        "audIntensity",
        "audIonStorms",
        "audLevelUps",
        "audMaster",
        "audMood",
        "audMoodTarget",
        "audMorseHeard",
        "audMuffled",
        "audMusic",
        "audMuted",
        "audNight",
        "audOutput",
        "audPowerSeqs",
        "audPressurised",
        "audProximityBeeps",
        "audRadio",
        "audRadioOpen",
        "audRadioPlayed",
        "audRadioPlaying",
        "audRadioStation",
        "audRadioTrack",
        "audScoops",
        "audSfx",
        "audShieldCrackles",
        "audSignalList",
        "audSignalsDecoded",
        "audSonicBooms",
        "audStationsHeard",
        "audStingers",
        "audThunders",
        "audTracks",
        "audUi",
        "audUiVoices",
        "audVacuumRealism",
        "autoSaveHistory",
        "bankLoans",
        "beaconsPlaced",
        "biggestDeal",
        "blueprints",
        "canyonRacesWon",
        "cargo",
        "chaffCharges",
        "charityDonated",
        "cloudSaves",
        "coldThrusters",
        "colonizationProgress",
        "cometsHarvested",
        "contaminatedLots",
        "contractsCompleted",
        "courierContracts",
        "credits",
        "dockingFeesPaid",
        "empHardening",
        "enemiesDefeated",
        "engineerOverdriveCount",
        "equippedOrdnance",
        "equippedWeapon",
        "escapePods",
        "escorts",
        "exobiologySamples",
        "explorersGuildRank",
        "extraFuelTanks",
        "factionMilitaryRank",
        "factionReputation",
        "flareCharges",
        "fleetCarrierOwned",
        "fsdEngLevel",
        "fsdSupercharge",
        "fuel",
        "fuelScoopFilter",
        "gateTollsPaid",
        "geoDataCredits",
        "geoListings",
        "gfxAces",
        "gfxAnamorphic",
        "gfxAo",
        "gfxArcs",
        "gfxAutoExposure",
        "gfxBloom",
        "gfxCascades",
        "gfxChromPulses",
        "gfxChromatic",
        "gfxCondensation",
        "gfxCrack",
        "gfxCracks",
        "gfxDebris",
        "gfxDebrisList",
        "gfxDecalList",
        "gfxDecals",
        "gfxDiegetic",
        "gfxDof",
        "gfxEmissive",
        "gfxExposure",
        "gfxFlare",
        "gfxFlicker",
        "gfxFoil",
        "gfxFrost",
        "gfxFrostEvents",
        "gfxFxaa",
        "gfxGodRays",
        "gfxGrain",
        "gfxGrids",
        "gfxHdr",
        "gfxHyperspace",
        "gfxIce",
        "gfxIceMelts",
        "gfxLaser",
        "gfxLasers",
        "gfxMetallic",
        "gfxMsaa",
        "gfxNebulaDensity",
        "gfxNormal",
        "gfxPbr",
        "gfxPilotVisible",
        "gfxProbeIntensity",
        "gfxQuality",
        "gfxReverseZ",
        "gfxRipples",
        "gfxRoughness",
        "gfxScreenshots",
        "gfxShadows",
        "gfxShafts",
        "gfxShockwaves",
        "gfxSparks",
        "gfxTess",
        "gfxVignette",
        "gfxWide",
        "grantedPermits",
        "guardianArtifactsCollected",
        "gx",
        "gy",
        "gyro",
        "gz",
        "harvestedPlanets",
        "haulContracts",
        "headlightsOn",
        "heatSinks",
        "homeStationId",
        "homeStationLoyalty",
        "hull",
        "hullType",
        "jettisonCount",
        "lang",
        "level",
        "loanCreditScore",
        "loyaltyTickets",
        "marketSieges",
        "medicalPermit",
        "mineAnonymousCredits",
        "mineAsteroidMaps",
        "mineComets",
        "mineContests",
        "mineDarkMatter",
        "mineDiamonds",
        "mineExtractedValue",
        "mineGasScoops",
        "mineHazDeaths",
        "mineHeat",
        "mineHotspotList",
        "mineHotspots",
        "mineInteriors",
        "mineLaser",
        "mineLimpets",
        "mineLimpetsLost",
        "mineNeutronium",
        "mineOrePool",
        "mineOreQuality",
        "minePainite",
        "mineParasites",
        "minePlatforms",
        "mineRefineryBins",
        "mineRefineryEff",
        "mineRefineryHeat",
        "mineRefineryRunning",
        "mineScavTons",
        "mineSessionCredits",
        "mineSessionTons",
        "mineSkillLevel",
        "mineSkillXp",
        "mineSurfaceMined",
        "mineTons",
        "mineTritium",
        "mineTutorialStep",
        "mineWarSalvage",
        "miningRights",
        "miningSyndicateMember",
        "missiles",
        "missions",
        "multiCannonAmmo",
        "muted",
        "netAntiCheatFlags",
        "netArena",
        "netBeacons",
        "netBeaconsDropped",
        "netBounties",
        "netCarrierCredits",
        "netCarrierJumps",
        "netCarrierMetals",
        "netCarrierNameAr",
        "netCarrierNameEn",
        "netCarrierOwned",
        "netCarrierTritium",
        "netChatTranslations",
        "netChatUnread",
        "netClaims",
        "netCloudConflicts",
        "netCloudLastSync",
        "netCloudPush",
        "netCloudSaves",
        "netConduct",
        "netCoop",
        "netCoordinatesShared",
        "netCrossPlay",
        "netDropsClaimed",
        "netDuelsWon",
        "netEconomyStations",
        "netExpeditionJoins",
        "netExpeditions",
        "netFriends",
        "netGhostReplays",
        "netGhostShips",
        "netGoals",
        "netLanHost",
        "netLanSessions",
        "netLeaderboard",
        "netLeaderboardRank",
        "netMulticrewPilot",
        "netMulticrewSeat",
        "netNotifyEnabled",
        "netNotifyQuiet",
        "netOnline",
        "netOpenPlayCount",
        "netOpenPlayGreetings",
        "netPilots",
        "netPlayGamesSigned",
        "netPlayGamesSync",
        "netPlayGamesTag",
        "netPollVotes",
        "netPortalEnabled",
        "netPortalUrl",
        "netPortalViews",
        "netPowerplayMoves",
        "netPriceReports",
        "netPrivacy",
        "netProbes",
        "netProbesDeployed",
        "netProtectedSystems",
        "netRescuesAnswered",
        "netScenarios",
        "netSessionCode",
        "netSessionSeconds",
        "netShareDisc",
        "netSolo",
        "netSpectatorActive",
        "netSpectatorMode",
        "netSpectatorTarget",
        "netSquadInvites",
        "netSquadron",
        "netTrades",
        "netTradesCompleted",
        "netTransport",
        "netVoiceEnabled",
        "netVoiceGate",
        "netVoiceRange",
        "netWingMissions",
        "notorietyLevel",
        "oreGrades",
        "outpostsBuilt",
        "paintJob",
        "passengerCabins",
        "passengers",
        "perfAppVersion",
        "perfAspectLayouts",
        "perfAssetPacks",
        "perfAssetValidations",
        "perfAutoPauseBattery",
        "perfAutoPauseCount",
        "perfAutoPauseEnabled",
        "perfAutoSaveHistory",
        "perfBackend",
        "perfBackupDay",
        "perfBackupName",
        "perfBatterySaver",
        "perfBundleEnabled",
        "perfCappedFrames",
        "perfCloudBackupExports",
        "perfCloudBackupImports",
        "perfContextLost",
        "perfContextRestored",
        "perfContrastMode",
        "perfCrashCount",
        "perfCrashExported",
        "perfCrashLogs",
        "perfCrashReporting",
        "perfDebugConsole",
        "perfDiagnosticsRuns",
        "perfFixedHz",
        "perfFloatingShifts",
        "perfFramesSampled",
        "perfGraphics",
        "perfGyroCalibrated",
        "perfGyroDrift",
        "perfHapticPulses",
        "perfHaptics",
        "perfHapticsIntensity",
        "perfInsetBottom",
        "perfInsetLeft",
        "perfInsetRight",
        "perfInsetTop",
        "perfKdocCoverage",
        "perfKeystoreAlias",
        "perfLargeText",
        "perfLeakFixed",
        "perfLeakOpenHandles",
        "perfLocaleAudit",
        "perfLod",
        "perfLowRam",
        "perfLowRamDowngrade",
        "perfMenuFps",
        "perfMultiTouchMax",
        "perfNotch",
        "perfPauseEvents",
        "perfPreserveEgl",
        "perfQuatRenormalisations",
        "perfR8Full",
        "perfRestorePoints",
        "perfRtlChecks",
        "perfSaveSlots",
        "perfSchemaMigrations",
        "perfSchemaRepaired",
        "perfSchemaVersion",
        "perfShaderFallback",
        "perfShaderVendor",
        "perfSignedRelease",
        "perfSpaceFps",
        "perfSpatialGrid",
        "perfSpatialObjects",
        "perfStationFps",
        "perfStreamBudgetMb",
        "perfStreamUsageMb",
        "perfStressHours",
        "perfStressRuns",
        "perfStrictBlocked",
        "perfStrictMode",
        "perfTalkBack",
        "perfTargetFps",
        "perfTelemetryOverlay",
        "perfTestSuites",
        "perfTextureFormat",
        "perfThermalLevel",
        "perfThermalTemp",
        "perfThrottleEnabled",
        "perfThumbnails",
        "perfTotalPhysicsSteps",
        "perfUpdateChannel",
        "perfVramAfter",
        "perfVramBefore",
        "physFsdCooldown",
        "physLastImpact",
        "physRadiationDose",
        "playerBountyCredits",
        "pnlLedger",
        "powerFocus",
        "prgAchChecked",
        "prgAchievements",
        "prgAlignment",
        "prgCallsign",
        "prgCallsignScans",
        "prgCertCentre",
        "prgCertCorners",
        "prgCertEarned",
        "prgCodex",
        "prgCodexCount",
        "prgCombatRank",
        "prgCombatXp",
        "prgCrew",
        "prgCrewHired",
        "prgCrewLost",
        "prgDailyDay",
        "prgDailyDone",
        "prgDirectiveWeek",
        "prgDossierBioAr",
        "prgDossierBioEn",
        "prgDossierSign",
        "prgEliteHorizon",
        "prgEquippedTitle",
        "prgExplorerRank",
        "prgExplorerXp",
        "prgFireworks",
        "prgIronBest",
        "prgIronDeaths",
        "prgIronLives",
        "prgIronStreak",
        "prgKarma",
        "prgLabLevel",
        "prgMasteries",
        "prgMenuTheme",
        "prgMilestones",
        "prgMode",
        "prgOrnament",
        "prgPresets",
        "prgPrestigeDanger",
        "prgPrestigeLv",
        "prgRankUps",
        "prgRelics",
        "prgResearchPts",
        "prgResearchTotal",
        "prgShipName",
        "prgShipReg",
        "prgShipRenames",
        "prgSkillPoints",
        "prgSkillSpent",
        "prgSkills",
        "prgSkillsTotal",
        "prgStarterPack",
        "prgStationBuilt",
        "prgStationDonated",
        "prgStationFunded",
        "prgThreatBase",
        "prgTitles",
        "prgTradeRank",
        "prgTradeXp",
        "prgTrophies",
        "prgWeapons",
        "px",
        "py",
        "pz",
        "quickRearmCount",
        "radiationShielding",
        "rareGoods",
        "rareGoodsCredit",
        "rareGoodsMarket",
        "restorePoints",
        "s7CodexIds",
        "s7Deaths",
        "s7Glyphs",
        "s7Journal",
        "s7News",
        "s7Riddles",
        "s7Rival",
        "sabotageMissions",
        "salvagedModules",
        "saveSlots",
        "scannedComets",
        "scannedCount",
        "scannedPlanets",
        "scbCharges",
        "sciAperture",
        "sciBand",
        "sciBioFound",
        "sciCampaignDay",
        "sciCmb",
        "sciConstellationIdx",
        "sciCoverage",
        "sciDeepScans",
        "sciDiscoveries",
        "sciDiscoveryList",
        "sciEvents",
        "sciExpeditionLog",
        "sciExposure",
        "sciFreq",
        "sciFurthestLy",
        "sciGoldilocks",
        "sciGwFixes",
        "sciHonored",
        "sciIceCores",
        "sciLabBoost",
        "sciLabSamples",
        "sciMappedBodies",
        "sciMetallicity",
        "sciMultiSpectral",
        "sciObservatoryArchives",
        "sciPhenomena",
        "sciPhotoMode",
        "sciPhotos",
        "sciPredictedEclipses",
        "sciProbes",
        "sciRadiation",
        "sciRecords",
        "sciSamplesCorrected",
        "sciSaturation",
        "sciScienceCredits",
        "sciSignals",
        "sciSpectralTaken",
        "sciStarfieldEpoch",
        "sciTuneProgress",
        "sciTunedPlanets",
        "sciTutorialStep",
        "sciWaypoints",
        "sciXenoDecoded",
        "sciZoom",
        "secondaryCurrency",
        "shield",
        "shieldBoosters",
        "shieldClass",
        "shipInsurance",
        "shipManufacturerSponsor",
        "signalsRescued",
        "solarBroken",
        "specialOrdnanceAmmo",
        "stationMarkets",
        "stnBioSamples",
        "stnClamp",
        "stnConcourses",
        "stnDepotRefuels",
        "stnDishSignals",
        "stnDockCalls",
        "stnElevator",
        "stnEmergencies",
        "stnFines",
        "stnFoundryParts",
        "stnGraveTons",
        "stnGravityBest",
        "stnHarborAlign",
        "stnHyperBoosts",
        "stnLastDock",
        "stnLights",
        "stnMailslots",
        "stnMegaScans",
        "stnMegavisited",
        "stnMeshHits",
        "stnModules",
        "stnPad",
        "stnParts",
        "stnPirateRaids",
        "stnPrisoners",
        "stnRaceBest",
        "stnRaceRuns",
        "stnRescueCredits",
        "stnRingAtmo",
        "stnRingTransits",
        "stnSolarAlign",
        "stnStationBuilt",
        "stnStationName",
        "stnTanks",
        "stnTugs",
        "stnVaults",
        "stnWalk",
        "stocks",
        "stolenLots",
        "styAiCombat",
        "styAiFormality",
        "styAiHumour",
        "styAiName",
        "styAiStyle",
        "styAiTalks",
        "styAiTrust",
        "styAmbushes",
        "styArchaeology",
        "styAssassinations",
        "styBetrayals",
        "styBlackBoxes",
        "styChapter",
        "styChaptersArr",
        "styCinematics",
        "styCiphers",
        "styCompanionPts",
        "styCompanionsArr",
        "styCompleted",
        "styContracts",
        "styContractsArr",
        "styCrisisActive",
        "styCrisisDays",
        "styCrisisKind",
        "styCrisisResolved",
        "styCrisisUnited",
        "styCrisisVictory",
        "styDecisionsArr",
        "styDeliveries",
        "styEcology",
        "styEncounters",
        "styEndingAr",
        "styEndingEn",
        "styEndless",
        "styEndlessUnlocked",
        "styEscorts",
        "styEvac",
        "styFlashbacks",
        "styGateCoords",
        "styGenShips",
        "styGlyphs",
        "styHonour",
        "styInboxArr",
        "styKeysFound",
        "styLogArr",
        "styMuseumArr",
        "styPath",
        "styPrologue",
        "styPrototypes",
        "styRelicsArr",
        "styRumorsClaimed",
        "styRumorsInv",
        "stySatellites",
        "styStealth",
        "styVip",
        "styWaves",
        "sysIndex",
        "sysSeed",
        "thrusterColor",
        "totalLy",
        "totalTradeProfit",
        "totalTradedTons",
        "tradeFleet",
        "tradeLicense",
        "tradeSkillLevel",
        "trfBodyguard",
        "trfCivScans",
        "trfConvoyEscorts",
        "trfDistress",
        "trfEvasion",
        "trfFocusCmds",
        "trfFocusTarget",
        "trfFriendlyFire",
        "trfGateWait",
        "trfGhosts",
        "trfGrudges",
        "trfIff",
        "trfIncidents",
        "trfInterdicts",
        "trfLightSignals",
        "trfLog",
        "trfLoot",
        "trfNightHours",
        "trfPassengers",
        "trfRep",
        "trfRescues",
        "trfRivals",
        "trfRivalsBeaten",
        "trfScCut",
        "trfScans",
        "trfShipsMet",
        "trfShipsScanned",
        "trfSmugglers",
        "trfStopped",
        "trfWakeScans",
        "trfWakesFollowed",
        "trfWarnings",
        "trfWingComments",
        "trfWingIntercepts",
        "uiAcademyActive",
        "uiAcademyDone",
        "uiAcademyIndex",
        "uiCameraRig",
        "uiCleanHud",
        "uiColorblind",
        "uiDeadzone",
        "uiDistanceLy",
        "uiFoldable",
        "uiFov",
        "uiGamepad",
        "uiGyroSens",
        "uiHudElements",
        "uiHudOpacity",
        "uiHudScale",
        "uiInvertY",
        "uiJumps",
        "uiKills",
        "uiMapEconomy",
        "uiMapPitch",
        "uiMapSecurity",
        "uiMapStarKind",
        "uiMapUnexplored",
        "uiMapYaw",
        "uiMapZoom",
        "uiMined",
        "uiMissileCams",
        "uiMissionsDone",
        "uiOrbitDist",
        "uiOrbitPitch",
        "uiOrbitYaw",
        "uiPitchCurve",
        "uiPowerPreset",
        "uiProfileId",
        "uiProfiles",
        "uiReduceFlicker",
        "uiReduceShake",
        "uiRollCurve",
        "uiRoutes",
        "uiScheme",
        "uiTapLocks",
        "uiTextScale",
        "uiTimeWarp",
        "uiTips",
        "uiToastsShown",
        "uiTopSpeed",
        "uiTrail",
        "uiWarped",
        "uiYawCurve",
        "unlockedHybridModules",
        "unlockedShips",
        "upgrades",
        "visitedSeeds",
        "volatileRuns",
        "weaponMountMode",
        "wear",
        "wingmanCommand",
        "wingmanLevel",
        "wingmanOwned",
        "wingmanSquadCount",
        "wormholesTraversed",
        "xp"
    )

    fun isKnown(key: String): Boolean = key in KNOWN_TOP_LEVEL_KEYS

    /** One line per key family, for contributors (#774). */
    fun schemaDoc(): String {
        val groups = KNOWN_TOP_LEVEL_KEYS.groupBy { key ->
            val prefix = key.takeWhile { it.isLetter() }.lowercase()
            when {
                prefix.startsWith("aud") -> "audio"
                prefix.startsWith("prg") -> "progression"
                prefix.startsWith("net") -> "network"
                prefix.startsWith("perf") -> "performance"
                else -> "core"
            }
        }
        return groups.entries.sortedBy { it.key }.joinToString("\n") { (group, keys) ->
            // Include every registered key: a short preview is readable but
            // cannot serve as the schema reference or audit surface.
            "$group (${keys.size} keys): ${keys.sorted().joinToString(", ")}"
        }
    }
}
