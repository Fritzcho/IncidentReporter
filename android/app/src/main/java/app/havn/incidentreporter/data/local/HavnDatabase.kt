package app.havn.incidentreporter.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import app.havn.incidentreporter.model.Incident

@Database(
    entities = [Incident::class],
    version = 1,
    exportSchema = false
)
abstract class HavnDatabase : RoomDatabase() {
    abstract fun incidentDao(): IncidentDao

    companion object {
        @Volatile
        private var instance: HavnDatabase? = null

        fun getInstance(context: Context): HavnDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HavnDatabase::class.java,
                    "havn_incidents.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
