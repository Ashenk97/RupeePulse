package lk.rupeepulse.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import lk.rupeepulse.app.core.database.entity.CategoryEntity

@Dao
interface CategoryDao {
    @Query(
        """
        SELECT * FROM categories
        ORDER BY isIncomeCategory ASC, name COLLATE NOCASE ASC
        """,
    )
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    fun observeById(id: Long): Flow<CategoryEntity?>

    @Query("SELECT * FROM categories WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): CategoryEntity?

    @Query("SELECT * FROM categories")
    suspend fun getAll(): List<CategoryEntity>

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("UPDATE categories SET monthlyBudgetCents = :monthlyBudgetCents WHERE id = :id")
    suspend fun updateBudget(
        id: Long,
        monthlyBudgetCents: Long,
    )

    @Query("UPDATE categories SET isPaused = :paused WHERE id = :id")
    suspend fun setPaused(
        id: Long,
        paused: Boolean,
    )
}
