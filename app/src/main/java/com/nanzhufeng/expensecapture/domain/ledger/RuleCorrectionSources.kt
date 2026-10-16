package com.nanzhufeng.expensecapture.domain.ledger

/** Old rules stored bare numbers shared by two tables. Keep both possibilities, never guess a table. */
internal data class RuleCorrectionReference(val legacyId: Long? = null, val eventId: Long? = null, val unscopedId: Long? = null) {
    fun token(): String = when {
        unscopedId != null -> unscopedId.toString()
        legacyId != null && eventId != null -> "either-correction:$legacyId:$eventId"
        legacyId != null -> "legacy-correction:$legacyId"
        else -> "correction-event:${requireNotNull(eventId)}"
    }
}

internal object RuleCorrectionSources {
    fun parseToken(value: String): RuleCorrectionReference? {
        val token = value.trim()
        fun id(value: String) = value.toLongOrNull()?.takeIf { it > 0 }
        id(token)?.let { return RuleCorrectionReference(unscopedId = it) }
        if (token.startsWith("legacy-correction:")) return id(token.removePrefix("legacy-correction:"))?.let { RuleCorrectionReference(legacyId = it) }
        if (token.startsWith("correction-event:")) return id(token.removePrefix("correction-event:"))?.let { RuleCorrectionReference(eventId = it) }
        val parts = token.split(':')
        return if (parts.size == 3 && parts[0] == "either-correction") {
            val legacy = id(parts[1]) ?: return null
            val event = id(parts[2]) ?: return null
            RuleCorrectionReference(legacyId = legacy, eventId = event)
        } else null
    }

    fun parse(raw: String): List<RuleCorrectionReference>? {
        if (raw.isBlank()) return emptyList()
        val result = raw.split(',').map { parseToken(it) ?: return null }
        return result
    }

    fun legacyCandidates(raw: String): List<Long>? = parse(raw)?.map { it.legacyId ?: it.unscopedId ?: return null }
    fun eventCandidates(raw: String): List<Long>? = parse(raw)?.map { it.eventId ?: it.unscopedId ?: return null }
    fun possibleEventIds(raw: String): Set<Long> = parse(raw).orEmpty().mapNotNull { it.eventId ?: it.unscopedId }.toSet()
    fun legacy(raw: String): String = requireNotNull(parse(raw)).map { RuleCorrectionReference(legacyId = requireNotNull(it.unscopedId)) }.joinToString(",") { it.token() }
    fun events(raw: String): String = requireNotNull(parse(raw)).map { RuleCorrectionReference(eventId = requireNotNull(it.unscopedId)) }.joinToString(",") { it.token() }

    fun resolveForBackup(raw: String, legacyIds: Set<Long>, eventIds: Set<Long>): List<String> =
        requireNotNull(parse(raw)) { "个人规则来源引用格式非法" }.map { source ->
            val resolved = source.unscopedId?.let { id ->
                RuleCorrectionReference(legacyId = id.takeIf(legacyIds::contains), eventId = id.takeIf(eventIds::contains))
            } ?: source
            require(resolved.legacyId != null || resolved.eventId != null) { "个人规则来源修正不存在" }
            require(resolved.legacyId == null || resolved.legacyId in legacyIds) { "个人规则旧修正来源不存在" }
            require(resolved.eventId == null || resolved.eventId in eventIds) { "个人规则修正事件来源不存在" }
            resolved.token()
        }
}
