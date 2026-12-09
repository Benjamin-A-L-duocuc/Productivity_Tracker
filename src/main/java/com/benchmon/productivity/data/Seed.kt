package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock

object Seed {
    suspend fun seedIfEmpty(db: AppDatabase, clock: Clock) {
        if (db.goalDao().count() > 0) return

        val now = clock.nowMillis()
        val date = clock.logicalDateString()

        db.categoryDao().insert(CategoryEntity(name = "Study"))
        db.categoryDao().insert(CategoryEntity(name = "Finance"))

        val big = db.goalDao().insert(
            GoalEntity(title = "Career", type = "big", status = "bank", createdAt = now, updatedAt = now),
        )
        val active1 = db.goalDao().insert(
            GoalEntity(
                title = "Ship portfolio",
                type = "medium",
                parentId = big,
                status = "active",
                priority = 6,
                createdAt = now,
                updatedAt = now,
            ),
        )
        val active2 = db.goalDao().insert(
            GoalEntity(
                title = "Read 20 pages",
                type = "small",
                status = "active",
                priority = 4,
                createdAt = now,
                updatedAt = now,
            ),
        )

        val actionIds = db.goalDao().insertAll(
            listOf(
                GoalEntity(title = "Write case study", type = "action", parentId = active1, createdAt = now, updatedAt = now),
                GoalEntity(title = "Publish site", type = "action", parentId = active1, createdAt = now, updatedAt = now),
                GoalEntity(title = "Read ch. 1", type = "action", parentId = active2, createdAt = now, updatedAt = now),
                GoalEntity(title = "Read ch. 2", type = "action", parentId = active2, createdAt = now, updatedAt = now),
            ),
        )

        val freeTime = db.goalDao().insert(
            GoalEntity(title = "Learn guitar", type = "small", status = "free_time", createdAt = now, updatedAt = now),
        )
        db.goalDao().insert(
            GoalEntity(title = "Practice 15 min", type = "action", parentId = freeTime, createdAt = now, updatedAt = now),
        )

        val bank = db.goalDao().insert(
            GoalEntity(title = "Side project", type = "medium", status = "bank", createdAt = now, updatedAt = now),
        )
        db.goalDao().insert(
            GoalEntity(title = "Sketch idea", type = "action", parentId = bank, createdAt = now, updatedAt = now),
        )

        val habitIds = db.habitDao().insertAll(
            listOf(
                HabitEntity(name = "Stretch", section = "morning", createdAt = now),
                HabitEntity(name = "Water", section = "morning", createdAt = now),
                HabitEntity(name = "Journal", section = "morning", createdAt = now),
                HabitEntity(name = "Meditate", section = "morning", createdAt = now),
                HabitEntity(name = "Review day", section = "night", createdAt = now),
                HabitEntity(name = "No screens", section = "night", createdAt = now),
                HabitEntity(name = "Read", section = "night", createdAt = now),
                HabitEntity(name = "Walk", section = "other", createdAt = now),
            ),
        )

        db.habitCheckDao().insert(HabitCheckEntity(habitId = habitIds[0], date = date, checkedAt = now))
        db.habitCheckDao().insert(HabitCheckEntity(habitId = habitIds[1], date = date, checkedAt = now))

        db.actionCheckDao().insert(ActionCheckEntity(goalId = actionIds[0], date = date, checkedAt = now))
        db.actionCheckDao().insert(ActionCheckEntity(goalId = actionIds[2], date = date, checkedAt = now))

        listOf(
            "done_prompt",
            "edit_prompt",
            "delete_prompt",
            "demote_prompt",
            "hiatus",
            "morning",
            "night",
            "general",
        ).forEach { context ->
            db.messageTemplateDao().insert(
                MessageTemplateEntity(
                    context = context,
                    body = "Edit me",
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
    }
}
