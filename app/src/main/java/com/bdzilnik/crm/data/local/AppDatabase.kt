package com.bdzilnik.crm.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ClientEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        PresetEntity::class,
        BlacklistEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun orderDao(): OrderDao
    abstract fun clientDao(): ClientDao
    abstract fun presetDao(): PresetDao
    abstract fun blacklistDao(): BlacklistDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "bdzilnik.db").build()
    }
}
