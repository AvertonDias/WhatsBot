package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.RulePatternEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PatternDao {

    @Query("SELECT * FROM rule_patterns WHERE ruleId = :ruleId")
    fun getPatternsForRule(ruleId: Long): Flow<List<RulePatternEntity>>

    @Query("SELECT * FROM rule_patterns WHERE ruleId = :ruleId")
    suspend fun getPatternsForRuleSync(ruleId: Long): List<RulePatternEntity>

    @Query("SELECT * FROM rule_patterns")
    suspend fun getAllPatternsSync(): List<RulePatternEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPattern(pattern: RulePatternEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPatterns(patterns: List<RulePatternEntity>)

    @Query("DELETE FROM rule_patterns WHERE ruleId = :ruleId")
    suspend fun deletePatternsForRule(ruleId: Long)
}
