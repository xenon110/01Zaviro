package com.pulse.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pulse.app.data.datastore.PreferencesManager
import com.pulse.app.data.local.PulseDatabase
import com.pulse.app.data.local.dao.PulseDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE usage_sessions ADD COLUMN contextTag TEXT")
            db.execSQL("ALTER TABLE usage_sessions ADD COLUMN contextDetail TEXT")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PulseDatabase =
        Room.databaseBuilder(
            context,
            PulseDatabase::class.java,
            "pulse_internal.db"
        ).addMigrations(MIGRATION_1_2).fallbackToDestructiveMigration().build()

    @Provides
    fun providePulseDao(db: PulseDatabase): PulseDao = db.pulseDao()

    @Provides
    @Singleton
    fun providePreferencesManager(@ApplicationContext context: Context): PreferencesManager =
        PreferencesManager(context)
}
