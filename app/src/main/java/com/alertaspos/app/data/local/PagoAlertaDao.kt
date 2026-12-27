package com.alertaspos.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PagoAlertaDao {
    @Query("SELECT * FROM pagos_alerta ORDER BY creadoEn DESC LIMIT :limit")
    fun observeLatest(limit: Int = 30): Flow<List<PagoAlertaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<PagoAlertaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PagoAlertaEntity)

    @Query(
        """
        DELETE FROM pagos_alerta
        WHERE id NOT IN (
            SELECT id FROM pagos_alerta ORDER BY creadoEn DESC LIMIT :keep
        )
        """,
    )
    suspend fun trimTo(keep: Int = 30)
}
