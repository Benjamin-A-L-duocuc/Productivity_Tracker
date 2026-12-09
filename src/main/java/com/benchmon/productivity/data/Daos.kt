package com.benchmon.productivity.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface GoalDao {
    @Query("SELECT * FROM goal WHERE status = 'active' ORDER BY priority DESC, id")
    suspend fun activeGoals(): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE status = 'free_time' ORDER BY priority DESC, id")
    suspend fun freeTimeGoals(): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE parent_id = :parentId AND type = 'action' ORDER BY created_at, id")
    suspend fun actionsFor(parentId: Long): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE status = :status ORDER BY priority DESC, id")
    suspend fun byStatus(status: String): List<GoalEntity>

    @Query("SELECT * FROM goal ORDER BY created_at, id")
    suspend fun all(): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE id = :id")
    suspend fun byId(id: Long): GoalEntity?

    @Query("SELECT COUNT(*) FROM goal")
    suspend fun count(): Int

    @Insert
    suspend fun insert(goal: GoalEntity): Long

    @Insert
    suspend fun insertAll(goals: List<GoalEntity>): List<Long>

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("DELETE FROM goal WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habit WHERE archived = 0 AND section = :section ORDER BY created_at, id")
    suspend fun bySection(section: String): List<HabitEntity>

    @Query("SELECT * FROM habit WHERE archived = 0 ORDER BY created_at, id")
    suspend fun allActive(): List<HabitEntity>

    @Query("SELECT COUNT(*) FROM habit")
    suspend fun count(): Int

    @Insert
    suspend fun insert(habit: HabitEntity): Long

    @Insert
    suspend fun insertAll(habits: List<HabitEntity>): List<Long>
}

@Dao
interface HabitCheckDao {
    @Query("SELECT habit_id FROM habit_check WHERE date = :date")
    suspend fun checkedHabitIds(date: String): List<Long>

    @Query("SELECT habit_id FROM habit_check WHERE date BETWEEN :start AND :end")
    suspend fun checkedHabitIdsBetween(start: String, end: String): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(check: HabitCheckEntity): Long

    @Query("DELETE FROM habit_check WHERE habit_id = :habitId AND date = :date")
    suspend fun delete(habitId: Long, date: String)
}

@Dao
interface ActionCheckDao {
    @Query("SELECT goal_id FROM action_check WHERE date = :date")
    suspend fun checkedGoalIds(date: String): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(check: ActionCheckEntity): Long

    @Query("DELETE FROM action_check WHERE goal_id = :goalId AND date = :date")
    suspend fun delete(goalId: Long, date: String)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY name")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM category")
    suspend fun count(): Int

    @Insert
    suspend fun insert(category: CategoryEntity): Long
}

@Dao
interface MessageTemplateDao {
    @Query(
        "SELECT * FROM message_template WHERE context = :context AND active = 1 " +
            "ORDER BY updated_at DESC LIMIT 1",
    )
    suspend fun activeFor(context: String): MessageTemplateEntity?

    @Query("SELECT COUNT(*) FROM message_template")
    suspend fun count(): Int

    @Insert
    suspend fun insert(template: MessageTemplateEntity): Long
}
