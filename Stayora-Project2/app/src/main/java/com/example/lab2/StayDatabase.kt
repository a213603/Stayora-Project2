
package com.example.lab2

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [StayEntity::class],
    version = 1,
    exportSchema = false
)
abstract class StayDatabase : RoomDatabase() {

    abstract fun stayDao(): StayDao

    companion object {

        @Volatile
        private var INSTANCE: StayDatabase? = null

        fun getDatabase(context: Context): StayDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    StayDatabase::class.java,
                    "stayora_database"
                ).build()

                INSTANCE = instance
                instance
            }
        }
    }
}
