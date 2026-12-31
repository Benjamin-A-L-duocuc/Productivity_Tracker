package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.domain.GateEditorOptions
import com.benchmon.productivity.domain.GateEvaluation
import com.benchmon.productivity.domain.GateRequirementView
import com.benchmon.productivity.domain.GateRuleEdit
import com.benchmon.productivity.domain.GateRuleSummary
import com.benchmon.productivity.domain.GateSchedule
import com.benchmon.productivity.domain.GateSession
import com.benchmon.productivity.domain.GateSourceOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GateRepository(
    private val appRuleDao: AppRuleDao,
    private val appRuleRequirementDao: AppRuleRequirementDao,
    private val gateEventDao: GateEventDao,
    private val bypassEventDao: BypassEventDao,
    private val goalDao: GoalDao,
    private val habitDao: HabitDao,
    private val habitGroupDao: HabitGroupDao,
    private val habitGroupMemberDao: HabitGroupMemberDao,
    private val habitCheckDao: HabitCheckDao,
    private val actionCheckDao: ActionCheckDao,
    private val messageTemplateDao: MessageTemplateDao,
    private val settingDao: SettingDao,
    private val clock: Clock,
    private val transaction: TransactionRunner,
) {
    suspend fun ruleForPackage(appPackage: String): AppRuleEntity? =
        withContext(Dispatchers.IO) { appRuleDao.byPackage(appPackage) }

    suspend fun loadRuleSummaries(): List<GateRuleSummary> = withContext(Dispatchers.IO) {
        val counts = appRuleRequirementDao.all().groupingBy { it.appRuleId }.eachCount()
        appRuleDao.all().map { rule ->
            GateRuleSummary(
                id = rule.id,
                appPackage = rule.appPackage,
                appLabel = rule.appLabel,
                enabled = rule.enabled,
                requirementCount = counts[rule.id] ?: 0,
                unlockUntil = rule.unlockUntil,
                relockAt = rule.relockAt,
            )
        }
    }

    suspend fun loadRuleEdit(ruleId: Long): GateRuleEdit? = withContext(Dispatchers.IO) {
        val rule = appRuleDao.byId(ruleId) ?: return@withContext null
        val requirements = appRuleRequirementDao.forRule(ruleId).mapNotNull { requirement ->
            resolveOption(requirement.sourceType, requirement.sourceId)
                ?: GateSourceOption(
                    sourceType = requirement.sourceType,
                    sourceId = requirement.sourceId,
                    label = "Removed ${requirement.sourceType}",
                    detail = requirement.sourceType,
                )
        }
        GateRuleEdit(
            id = rule.id,
            appPackage = rule.appPackage,
            appLabel = rule.appLabel,
            enabled = rule.enabled,
            unlockUntil = rule.unlockUntil,
            relockAt = rule.relockAt,
            requirements = requirements,
        )
    }

    suspend fun editorOptions(): GateEditorOptions = withContext(Dispatchers.IO) {
        val goals = goalDao.all()
        val byId = goals.associateBy { it.id }
        val activeHabits = habitDao.allActive()
        GateEditorOptions(
            habits = activeHabits.map { habit ->
                GateSourceOption(
                    sourceType = "habit",
                    sourceId = habit.id,
                    label = habit.name,
                    detail = "Habit · ${sectionTitle(habit.section)}",
                )
            },
            routines = buildList {
                listOf("morning" to "Morning routine", "night" to "Night routine")
                    .forEach { (section, label) ->
                        val names = activeHabits
                            .filter { it.section == section }
                            .map { it.name }
                        add(
                            GateSourceOption(
                                sourceType = "section",
                                sourceId = sectionRoutineId(section),
                                label = label,
                                detail = if (names.isEmpty()) {
                                    "Routine · no habits"
                                } else {
                                    "Routine · ${names.joinToString(", ")}"
                                },
                            ),
                        )
                    }
                habitGroupDao.all().forEach { group ->
                    val names = habitGroupMemberDao.habitIds(group.id)
                        .mapNotNull { habitDao.byId(it)?.name }
                    add(
                        GateSourceOption(
                            sourceType = "routine",
                            sourceId = group.id,
                            label = group.name,
                            detail = if (names.isEmpty()) "Routine · no habits" else "Routine · ${names.joinToString(", ")}",
                        ),
                    )
                }
            },
            actions = goals
                .filter { it.type == "action" && it.parentId != null && chainHasActive(it, byId) }
                .map { action ->
                    GateSourceOption(
                        sourceType = "action",
                        sourceId = action.id,
                        label = action.title,
                        detail = "Action · " + (
                            byId[action.parentId]?.title?.let { "under $it" } ?: "no parent"
                            ),
                    )
                },
        )
    }

    suspend fun createRule(
        appPackage: String,
        appLabel: String,
        requirements: List<GateSourceOption>,
        enabled: Boolean = true,
        unlockUntil: String? = null,
        relockAt: String? = null,
    ): Long = withContext(Dispatchers.IO) {
        val trimmedPackage = appPackage.trim()
        val trimmedLabel = appLabel.trim()
        require(trimmedPackage.isNotEmpty()) { "Package is required" }
        require(trimmedLabel.isNotEmpty()) { "App label is required" }
        validateTimes(unlockUntil, relockAt)?.let { throw IllegalArgumentException(it) }
        validateRequirements(requirements)
        if (appRuleDao.byPackage(trimmedPackage) != null) {
            throw IllegalArgumentException("A gate rule already exists for this app")
        }
        val now = clock.nowMillis()
        var ruleId = 0L
        transaction.run {
            ruleId = appRuleDao.insert(
                AppRuleEntity(
                    appPackage = trimmedPackage,
                    appLabel = trimmedLabel,
                    enabled = enabled,
                    unlockUntil = GateSchedule.normalizeUnlockUntil(unlockUntil),
                    relockAt = GateSchedule.normalizeRelockAt(relockAt),
                    createdAt = now,
                ),
            )
            writeRequirements(ruleId, requirements)
        }
        ruleId
    }

    suspend fun updateRule(
        ruleId: Long,
        enabled: Boolean,
        unlockUntil: String?,
        relockAt: String?,
        requirements: List<GateSourceOption>,
    ) = withContext(Dispatchers.IO) {
        validateTimes(unlockUntil, relockAt)?.let { throw IllegalArgumentException(it) }
        validateRequirements(requirements)
        transaction.run {
            val rule = appRuleDao.byId(ruleId) ?: throw IllegalArgumentException("Rule not found")
            appRuleDao.update(
                rule.copy(
                    enabled = enabled,
                    unlockUntil = GateSchedule.normalizeUnlockUntil(unlockUntil),
                    relockAt = GateSchedule.normalizeRelockAt(relockAt),
                ),
            )
            appRuleRequirementDao.deleteForRule(ruleId)
            writeRequirements(ruleId, requirements)
        }
    }

    suspend fun setEnabled(ruleId: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        val rule = appRuleDao.byId(ruleId) ?: return@withContext
        appRuleDao.update(rule.copy(enabled = enabled))
    }

    suspend fun deleteRule(ruleId: Long) = withContext(Dispatchers.IO) {
        appRuleDao.deleteById(ruleId)
    }

    suspend fun evaluate(ruleId: Long): GateEvaluation? = withContext(Dispatchers.IO) {
        val rule = appRuleDao.byId(ruleId) ?: return@withContext null
        evaluateRule(rule, clock.logicalDate())
    }

    suspend fun ensureSession(ruleId: Long): GateSession? = withContext(Dispatchers.IO) {
        val rule = appRuleDao.byId(ruleId) ?: return@withContext null
        val date = clock.logicalDate()
        val evaluation = evaluateRule(rule, date)
        val message = messageTemplateDao.activeFor("bypass_screen")?.body

        val now = clock.nowMillis()
        val start = clock.logicalDayStart(date)
        val end = clock.logicalDayStart(date.plusDays(1)) - 1
        val bypassLimit = readBypassMaxPerDay()
        val bypassRemaining = (bypassLimit - bypassEventDao.countBetween(start, end))
            .coerceAtLeast(0)
        if (!rule.enabled) {
            return@withContext GateSession(
                unlocked = true,
                lockedForDay = false,
                expiryAt = null,
                evaluation = evaluation,
                message = message,
                bypassAttemptsRemaining = bypassRemaining,
                bypassAttemptsLimit = bypassLimit,
            )
        }

        val expiry = GateSchedule.expiryAt(
            unlockUntil = rule.unlockUntil,
            relockAt = rule.relockAt,
            date = date,
            zone = clock.zone(),
        )
        val last = gateEventDao.latestBetween(rule.id, start, end)

        when (last?.eventType) {
            "unlocked" -> {
                if (now < expiry) {
                    return@withContext GateSession(
                        unlocked = true,
                        lockedForDay = false,
                        expiryAt = expiry,
                        evaluation = evaluation,
                        message = message,
                        bypassAttemptsRemaining = bypassRemaining,
                        bypassAttemptsLimit = bypassLimit,
                    )
                }
                gateEventDao.insert(
                    GateEventEntity(appRuleId = rule.id, eventType = "relocked", occurredAt = now),
                )
                return@withContext GateSession(
                    unlocked = false,
                    lockedForDay = true,
                    expiryAt = expiry,
                    evaluation = evaluation,
                    message = message,
                    bypassAttemptsRemaining = bypassRemaining,
                    bypassAttemptsLimit = bypassLimit,
                )
            }

            "relocked" -> return@withContext GateSession(
                unlocked = false,
                lockedForDay = true,
                expiryAt = expiry,
                evaluation = evaluation,
                message = message,
                bypassAttemptsRemaining = bypassRemaining,
                bypassAttemptsLimit = bypassLimit,
            )

            "bypassed" -> {
                val bypassExpiry = bypassEventDao.latestBetween(rule.id, start, end)
                    ?.let { it.occurredAt + readBypassDurationMinutes() * 60_000L }
                if (bypassExpiry != null && now < bypassExpiry) {
                    return@withContext GateSession(
                        unlocked = true,
                        lockedForDay = false,
                        expiryAt = bypassExpiry,
                        evaluation = evaluation,
                        message = message,
                        bypassAttemptsRemaining = bypassRemaining,
                        bypassAttemptsLimit = bypassLimit,
                    )
                }
            }
        }

        if (evaluation.allSatisfied) {
            if (now < expiry) {
                gateEventDao.insert(
                    GateEventEntity(appRuleId = rule.id, eventType = "unlocked", occurredAt = now),
                )
                GateSession(
                    unlocked = true,
                    lockedForDay = false,
                    expiryAt = expiry,
                    evaluation = evaluation,
                    message = message,
                    bypassAttemptsRemaining = bypassRemaining,
                    bypassAttemptsLimit = bypassLimit,
                )
            } else {
                GateSession(
                    unlocked = false,
                    lockedForDay = true,
                    expiryAt = expiry,
                    evaluation = evaluation,
                    message = message,
                    bypassAttemptsRemaining = bypassRemaining,
                    bypassAttemptsLimit = bypassLimit,
                )
            }
        } else {
            GateSession(
                unlocked = false,
                lockedForDay = false,
                expiryAt = null,
                evaluation = evaluation,
                message = message,
                bypassAttemptsRemaining = bypassRemaining,
                bypassAttemptsLimit = bypassLimit,
            )
        }
    }

    suspend fun logBypass(ruleId: Long): Long? = withContext(Dispatchers.IO) {
        val now = clock.nowMillis()
        val date = clock.logicalDate()
        val start = clock.logicalDayStart(date)
        val end = clock.logicalDayStart(date.plusDays(1)) - 1
        val limit = readBypassMaxPerDay()
        val durationMs = readBypassDurationMinutes() * 60_000L
        var expiry: Long? = null
        transaction.run {
            if (bypassEventDao.countBetween(start, end) >= limit) return@run
            bypassEventDao.insert(BypassEventEntity(appRuleId = ruleId, occurredAt = now))
            gateEventDao.insert(
                GateEventEntity(appRuleId = ruleId, eventType = "bypassed", occurredAt = now),
            )
            expiry = now + durationMs
        }
        expiry
    }

    suspend fun bypassDurationMinutes(): Int = withContext(Dispatchers.IO) {
        readBypassDurationMinutes()
    }

    suspend fun setBypassDurationMinutes(minutes: Int) = withContext(Dispatchers.IO) {
        require(minutes in MIN_BYPASS_DURATION_MINUTES..MAX_BYPASS_DURATION_MINUTES) {
            "Bypass duration must be between " +
                "$MIN_BYPASS_DURATION_MINUTES and $MAX_BYPASS_DURATION_MINUTES minutes"
        }
        settingDao.put(SettingEntity(BYPASS_DURATION_KEY, minutes.toString()))
    }

    suspend fun bypassMaxPerDay(): Int = withContext(Dispatchers.IO) {
        readBypassMaxPerDay()
    }

    suspend fun setBypassMaxPerDay(attempts: Int) = withContext(Dispatchers.IO) {
        require(attempts in MIN_BYPASS_MAX_PER_DAY..MAX_BYPASS_MAX_PER_DAY) {
            "Bypass attempts per day must be between " +
                "$MIN_BYPASS_MAX_PER_DAY and $MAX_BYPASS_MAX_PER_DAY"
        }
        settingDao.put(SettingEntity(BYPASS_MAX_PER_DAY_KEY, attempts.toString()))
    }

    private suspend fun readBypassDurationMinutes(): Int =
        settingDao.get(BYPASS_DURATION_KEY)
            ?.trim()
            ?.toIntOrNull()
            ?.coerceIn(MIN_BYPASS_DURATION_MINUTES, MAX_BYPASS_DURATION_MINUTES)
            ?: DEFAULT_BYPASS_DURATION_MINUTES

    private suspend fun readBypassMaxPerDay(): Int =
        settingDao.get(BYPASS_MAX_PER_DAY_KEY)
            ?.trim()
            ?.toIntOrNull()
            ?.coerceIn(MIN_BYPASS_MAX_PER_DAY, MAX_BYPASS_MAX_PER_DAY)
            ?: DEFAULT_BYPASS_MAX_PER_DAY

    private suspend fun evaluateRule(
        rule: AppRuleEntity,
        date: java.time.LocalDate,
    ): GateEvaluation {
        val dateString = date.toString()
        val checkedHabits = habitCheckDao.checkedHabitIds(dateString).toSet()
        val checkedActions = actionCheckDao.checkedGoalIds(dateString).toSet()
        val goals = goalDao.all()
        val byId = goals.associateBy { it.id }

        val requirements = appRuleRequirementDao.forRule(rule.id).map { requirement ->
            when (requirement.sourceType) {
                "habit" -> {
                    val habit = habitDao.byId(requirement.sourceId)
                    if (habit == null || habit.archived) {
                        GateRequirementView(
                            requirementId = requirement.id,
                            sourceType = "habit",
                            sourceId = requirement.sourceId,
                            label = habit?.name ?: "Removed habit",
                            detail = "Habit",
                            satisfied = true,
                        )
                    } else {
                        GateRequirementView(
                            requirementId = requirement.id,
                            sourceType = "habit",
                            sourceId = habit.id,
                            label = habit.name,
                            detail = "Habit · ${sectionTitle(habit.section)}",
                            satisfied = habit.id in checkedHabits,
                        )
                    }
                }

                "routine" -> {
                    val group = habitGroupDao.byId(requirement.sourceId)
                    val memberIds = habitGroupMemberDao.habitIds(requirement.sourceId)
                    val activeMembers = memberIds.mapNotNull { habitDao.byId(it) }
                        .filter { !it.archived }
                    val satisfied = activeMembers.all { it.id in checkedHabits }
                    GateRequirementView(
                        requirementId = requirement.id,
                        sourceType = "routine",
                        sourceId = requirement.sourceId,
                        label = group?.name ?: "Removed routine",
                        detail = if (activeMembers.isEmpty()) {
                            "Routine · no habits"
                        } else {
                            "Routine · ${activeMembers.count { it.id in checkedHabits }}/${activeMembers.size}"
                        },
                        satisfied = satisfied,
                    )
                }

                "section" -> {
                    val section = sectionForRoutineId(requirement.sourceId)
                    val activeMembers = if (section == null) {
                        emptyList()
                    } else {
                        habitDao.allActive().filter { it.section == section }
                    }
                    GateRequirementView(
                        requirementId = requirement.id,
                        sourceType = "section",
                        sourceId = requirement.sourceId,
                        label = section?.let { "${sectionTitle(it)} routine" } ?: "Removed routine",
                        detail = if (activeMembers.isEmpty()) {
                            "Routine · no habits"
                        } else {
                            "Routine · ${activeMembers.count { it.id in checkedHabits }}/${activeMembers.size}"
                        },
                        satisfied = activeMembers.all { it.id in checkedHabits },
                    )
                }

                "action" -> {
                    val action = byId[requirement.sourceId]
                    val eligible = action != null && action.type == "action" && chainHasActive(action, byId)
                    val parentTitle = action?.parentId?.let { byId[it]?.title }
                    GateRequirementView(
                        requirementId = requirement.id,
                        sourceType = "action",
                        sourceId = requirement.sourceId,
                        label = action?.title ?: "Removed action",
                        detail = when {
                            action == null -> "Action"
                            parentTitle != null -> "Action · under $parentTitle"
                            else -> "Action"
                        },
                        satisfied = eligible && action!!.id in checkedActions,
                    )
                }

                else -> GateRequirementView(
                    requirementId = requirement.id,
                    sourceType = requirement.sourceType,
                    sourceId = requirement.sourceId,
                    label = "Unknown requirement",
                    detail = requirement.sourceType,
                    satisfied = true,
                )
            }
        }

        return GateEvaluation(
            ruleId = rule.id,
            appPackage = rule.appPackage,
            appLabel = rule.appLabel,
            requirements = requirements,
        )
    }

    private suspend fun resolveOption(sourceType: String, sourceId: Long): GateSourceOption? =
        when (sourceType) {
            "habit" -> habitDao.byId(sourceId)?.let { habit ->
                GateSourceOption(
                    sourceType = "habit",
                    sourceId = habit.id,
                    label = habit.name,
                    detail = "Habit · ${sectionTitle(habit.section)}",
                )
            }

            "routine" -> habitGroupDao.byId(sourceId)?.let { group ->
                GateSourceOption(
                    sourceType = "routine",
                    sourceId = group.id,
                    label = group.name,
                    detail = "Routine",
                )
            }

            "section" -> sectionForRoutineId(sourceId)?.let { section ->
                val count = habitDao.allActive().count { it.section == section }
                GateSourceOption(
                    sourceType = "section",
                    sourceId = sourceId,
                    label = "${sectionTitle(section)} routine",
                    detail = if (count == 0) "Routine · no habits" else "Routine · $count habit(s)",
                )
            }

            "action" -> goalDao.byId(sourceId)?.let { action ->
                GateSourceOption(
                    sourceType = "action",
                    sourceId = action.id,
                    label = action.title,
                    detail = "Action",
                )
            }

            else -> null
        }

    private suspend fun validateRequirements(requirements: List<GateSourceOption>) {
        require(requirements.isNotEmpty()) { "Add at least one requirement" }
        val goals = goalDao.all()
        val byId = goals.associateBy { it.id }
        requirements.forEach { requirement ->
            when (requirement.sourceType) {
                "habit" -> {
                    val habit = habitDao.byId(requirement.sourceId)
                    require(habit != null && !habit.archived) { "Habit is no longer available" }
                }

                "routine" -> {
                    require(habitGroupDao.byId(requirement.sourceId) != null) {
                        "Routine is no longer available"
                    }
                }

                "section" -> {
                    require(sectionForRoutineId(requirement.sourceId) != null) {
                        "Routine is no longer available"
                    }
                }

                "action" -> {
                    val action = byId[requirement.sourceId]
                    require(action != null && action.type == "action") {
                        "Action is no longer available"
                    }
                    require(chainHasActive(action!!, byId)) {
                        "That action's parent chain has no active Big 3 goal"
                    }
                }

                else -> throw IllegalArgumentException("Unknown requirement type")
            }
        }
    }

    private fun validateTimes(unlockUntil: String?, relockAt: String?): String? =
        GateSchedule.validate(unlockUntil, relockAt)

    private suspend fun writeRequirements(
        ruleId: Long,
        requirements: List<GateSourceOption>,
    ) {
        requirements.forEachIndexed { index, requirement ->
            appRuleRequirementDao.insert(
                AppRuleRequirementEntity(
                    appRuleId = ruleId,
                    sourceType = requirement.sourceType,
                    sourceId = requirement.sourceId,
                    position = index,
                ),
            )
        }
    }

    private fun chainHasActive(action: GoalEntity, byId: Map<Long, GoalEntity>): Boolean {
        var current = action.parentId?.let { byId[it] }
        var guard = 0
        while (current != null && guard < 32) {
            if (current.status == "active") return true
            current = current.parentId?.let { byId[it] }
            guard++
        }
        return false
    }

    private fun sectionTitle(section: String): String = when (section) {
        "morning" -> "Morning"
        "night" -> "Night"
        else -> "Other"
    }

    private fun sectionRoutineId(section: String): Long = when (section) {
        "morning" -> 1L
        "night" -> 2L
        else -> 0L
    }

    private fun sectionForRoutineId(id: Long): String? = when (id) {
        1L -> "morning"
        2L -> "night"
        else -> null
    }

    companion object {
        const val BYPASS_DURATION_KEY = "bypass_duration_minutes"
        const val DEFAULT_BYPASS_DURATION_MINUTES = 10
        const val MIN_BYPASS_DURATION_MINUTES = 1
        const val MAX_BYPASS_DURATION_MINUTES = 120

        const val BYPASS_MAX_PER_DAY_KEY = "bypass_max_per_day"
        const val DEFAULT_BYPASS_MAX_PER_DAY = 3
        const val MIN_BYPASS_MAX_PER_DAY = 0
        const val MAX_BYPASS_MAX_PER_DAY = 20
    }
}
