package com.deepalhome.app.api

import org.json.JSONArray
import org.json.JSONObject

/**
 * Small JSON helpers.
 *
 * Request bodies are written by [encode] so they are compact and byte-for-byte
 * predictable (Android's JSONObject escapes "/" and may reorder keys).
 * Responses are read with Android's built-in org.json, through the null-safe
 * helpers below. Only the org.json methods that exist on Android are used.
 */
internal object Json {

    fun encode(value: Any?): String = StringBuilder().also { write(it, value) }.toString()

    private fun write(sb: StringBuilder, value: Any?) {
        when (value) {
            null -> sb.append("null")
            is String -> quote(sb, value)
            is Boolean -> sb.append(if (value) "true" else "false")
            is Int, is Long, is Short, is Byte -> sb.append(value.toString())
            is Double -> sb.append(numberText(value))
            is Float -> sb.append(numberText(value.toDouble()))
            is Number -> sb.append(value.toString())
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    quote(sb, k.toString())
                    sb.append(':')
                    write(sb, v)
                }
                sb.append('}')
            }
            is List<*> -> {
                sb.append('[')
                value.forEachIndexed { i, v ->
                    if (i > 0) sb.append(',')
                    write(sb, v)
                }
                sb.append(']')
            }
            else -> quote(sb, value.toString())
        }
    }

    private fun numberText(d: Double): String =
        if (d.isFinite() && d == Math.floor(d) && Math.abs(d) < 1e15) d.toLong().toString() else d.toString()

    private fun quote(sb: StringBuilder, s: String) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch < ' ') sb.append(String.format("\\u%04x", ch.code)) else sb.append(ch)
            }
        }
        sb.append('"')
    }
}

/** The value for [key], or null when it is missing or JSON null. */
internal fun JSONObject.raw(key: String): Any? {
    val v = opt(key)
    return if (v == null || v === JSONObject.NULL) null else v
}

internal fun JSONObject.obj(key: String): JSONObject? = raw(key) as? JSONObject
internal fun JSONObject.arr(key: String): JSONArray? = raw(key) as? JSONArray

/** A scalar as text, or null for missing/null/objects/arrays. */
internal fun JSONObject.text(key: String): String? = scalarText(raw(key))

internal fun JSONArray.rawAt(index: Int): Any? {
    if (index < 0 || index >= length()) return null
    val v = opt(index)
    return if (v == null || v === JSONObject.NULL) null else v
}

internal fun scalarText(v: Any?): String? = when (v) {
    null, is JSONObject, is JSONArray -> null
    is String -> v
    is Double -> if (v == Math.floor(v) && v.isFinite()) v.toLong().toString() else v.toString()
    else -> v.toString()
}

/** Python-compatible float parsing: numbers and numeric strings, finite only. */
internal fun asDouble(v: Any?): Double? {
    val d = when (v) {
        null -> null
        is Boolean -> if (v) 1.0 else 0.0
        is Number -> v.toDouble()
        is String -> v.trim().toDoubleOrNull()
        else -> null
    }
    return if (d != null && d.isFinite()) d else null
}

/** Python-compatible int parsing (truncates "85.7" to 85). */
internal fun asLong(v: Any?): Long? = when (v) {
    null -> null
    is Boolean -> if (v) 1L else 0L
    is Int -> v.toLong()
    is Long -> v
    is Short -> v.toLong()
    is Byte -> v.toLong()
    is String -> v.trim().toLongOrNull() ?: asDouble(v)?.toLong()
    else -> asDouble(v)?.toLong()
}

internal fun asInt(v: Any?): Int? = asLong(v)?.let {
    if (it in Int.MIN_VALUE..Int.MAX_VALUE) it.toInt() else null
}

/**
 * Looks through a cloud reply for anything that names a software version (car software, T-box,
 * head unit, OTA). Changan doesn't document a version field, so this matches by key name and returns
 * (key, value) pairs, nearest first. App/phone version fields that the app itself sends are skipped.
 */
internal fun findSoftwareVersions(json: Any?, depth: Int = 0, out: MutableList<Pair<String, String>> = mutableListOf()): List<Pair<String, String>> {
    if (depth > 5 || out.size >= 8) return out
    val match = Regex("(?i)(version|firmware|softver|swver|sw_ver|otaver|fota|tboxver|huver|dhuver)")
    val skip = Regex("(?i)(app|client|rom|os|api|protocol|sdk|phone)")
    when (json) {
        is JSONObject -> {
            val keys = json.keys().asSequence().toList()
            for (k in keys) {
                val v = json.opt(k)
                if (v !is JSONObject && v !is org.json.JSONArray && match.containsMatchIn(k) && !skip.containsMatchIn(k)) {
                    val text = scalarText(v)?.trim()
                    if (!text.isNullOrEmpty() && text != "null" && text != "0") out += k to text
                }
            }
            for (k in keys) { val v = json.opt(k); if (v is JSONObject || v is org.json.JSONArray) findSoftwareVersions(v, depth + 1, out) }
        }
        is org.json.JSONArray -> for (i in 0 until minOf(json.length(), 20)) findSoftwareVersions(json.opt(i), depth + 1, out)
    }
    return out
}
