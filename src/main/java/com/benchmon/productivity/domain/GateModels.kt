package com.benchmon.productivity.domain

import com.benchmon.productivity.core.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class GateSourceOption(
    val sourceType: String,
    val sourceId: Long,
    val label: String,
    val detail: String,
)

data class GateEditorOptions(
    val habits: List<GateSourceOption>,
    val routines: List<GateSourceOption>,
    val actions: List<GateSourceOption>,
)

data class GateRequirementView(
    val requirementId: Long,
    val sourceType: String,
    val sourceId: Long,
    val label: String,
    val detail: String,
    val satisfied: Boolean,
)

data class GateEvaluation(
    val ruleId: Long,
    val appPackage: String,
    val appLabel: String,
    val requirements: List<GateRequirementView>,
) {
    val allSatisfied: Boolean
        get() = requirements.isNotEmpty() && requirements.all { it.satisfied }
}

data class GateSession(
    val unlocked: Boolean,
    val lockedForDay: Boolean,
    val expiryAt: Long?,
    val evaluation: GateEvaluation,
    val message: String?,
    val bypassAttemptsRemaining: Int = 0,
    val bypassAttemptsLimit: Int = 0,
)

data class GateRuleSummary(
    val id: Long,
    val appPackage: String,
    val appLabel: String,
    val enabled: Boolean,
    val requirementCount: Int,
    val unlockUntil: String?,
    val relockAt: String?,
)

data class GateRuleEdit(
    val id: Long,
    val appPackage: String,
    val appLabel: String,
    val enabled: Boolean,
    val unlockUntil: String?,
    val relockAt: String?,
    val requirements: List<GateSourceOption>,
)

data class RoutineSummary(
    val id: Long,
    val name: String,
    val habitIds: List<Long>,
    val habitNames: List<String>,
)

object GateSchedule {
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("H:mm")

    fun normalizeUnlockUntil(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.isEmpty() || trimmed.equals("end_of_day", ignoreCase = true)) {
            null
        } else {
            trimmed
        }
    }

    fun normalizeRelockAt(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

    fun validate(unlockUntil: String?, relockAt: String?): String? {
        val unlock = unlockUntil?.trim().orEmpty()
        if (unlock.isNotEmpty() &&
            !unlock.equals("end_of_day", ignoreCase = true) &&
            parseTime(unlock) == null
        ) {
            return "Unlock time must be end_of_day or HH:MM"
        }
        val relock = relockAt?.trim().orEmpty()
        if (relock.isNotEmpty() && parseTime(relock) == null) {
            return "Relock time must be HH:MM"
        }
        return null
    }

    fun parseTime(raw: String?): LocalTime? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        return runCatching { LocalTime.parse(value, TIME_FORMAT) }.getOrNull()
            ?: runCatching { LocalTime.parse(value) }.getOrNull()
    }

    fun expiryAt(
        unlockUntil: String?,
        relockAt: String?,
        date: LocalDate,
        zone: ZoneId,
    ): Long {
        val dayStart = date.atTime(Clock.DAY_START_HOUR, 0)
        val nextDayStart = date.plusDays(1).atTime(Clock.DAY_START_HOUR, 0)
        var expiry = nextDayStart.atZone(zone).toInstant().toEpochMilli()

        fun scheduled(time: LocalTime): Long {
            val calendarDate = if (time < dayStart.toLocalTime()) date.plusDays(1) else date
            return calendarDate.atTime(time).atZone(zone).toInstant().toEpochMilli()
        }

        parseTime(unlockUntil)?.let { time ->
            val candidate = scheduled(time)
            if (candidate < expiry) expiry = candidate
        }
        parseTime(relockAt)?.let { time ->
            val candidate = scheduled(time)
            if (candidate < expiry) expiry = candidate
        }
        return expiry
    }
}
