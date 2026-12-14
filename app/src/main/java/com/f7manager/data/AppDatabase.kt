package com.f7manager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Team::class, Player::class, LineupSlot::class, Match::class, MatchPlayer::class],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun teamDao(): TeamDao
    abstract fun playerDao(): PlayerDao
    abstract fun lineupDao(): LineupDao
    abstract fun matchDao(): MatchDao

    companion object {
        /** v1 -> v2: escudo y colores del equipo. Conserva todos los datos. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE team ADD COLUMN crestPath TEXT")
                db.execSQL("ALTER TABLE team ADD COLUMN primaryColor INTEGER NOT NULL DEFAULT -14975173")
                db.execSQL("ALTER TABLE team ADD COLUMN playerTextColor INTEGER NOT NULL DEFAULT -1")
            }
        }

        /** v2 -> v3: datos de la liga y evento de calendario en los partidos. Conserva todos los datos. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE matches ADD COLUMN location TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN round INTEGER")
                db.execSQL("ALTER TABLE matches ADD COLUMN home INTEGER")
                db.execSQL("ALTER TABLE matches ADD COLUMN leagueKey TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN calendarEventId INTEGER")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "f7manager.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
