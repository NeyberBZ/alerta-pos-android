package com.alertaspos.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PagoAlertaEntity::class], version = 1, exportSchema = false)
abstract class AlertasDatabase : RoomDatabase() {
    abstract fun pagoAlertaDao(): PagoAlertaDao

    companion object {
        fun create(context: Context): AlertasDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AlertasDatabase::class.java,
                "alertas_pos.db",
            ).fallbackToDestructiveMigration().build()
    }
}
