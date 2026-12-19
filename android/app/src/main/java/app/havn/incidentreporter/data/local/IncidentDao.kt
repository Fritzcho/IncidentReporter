package app.havn.incidentreporter.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.havn.incidentreporter.model.Incident
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidentDao {
    @Query("SELECT * FROM incidents ORDER BY timestampEpochMs DESC")
    fun observeAll(): Flow<List<Incident>>

    @Query("SELECT * FROM incidents ORDER BY timestampEpochMs DESC")
    suspend fun getAll(): List<Incident>

    @Query("SELECT * FROM incidents WHERE externalId = :externalId LIMIT 1")
    suspend fun findByExternalId(externalId: String): Incident?

    @Query("SELECT * FROM incidents WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): Incident?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(incident: Incident)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(incidents: List<Incident>)

    @Query("UPDATE incidents SET stillThereCount = :stillThere, safeNowCount = :safeNow WHERE id = :id")
    suspend fun updateVotes(id: String, stillThere: Int, safeNow: Int)

    @Query("DELETE FROM incidents WHERE timestampEpochMs < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long): Int

    @Query("DELETE FROM incidents")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM incidents")
    suspend fun count(): Int
}
