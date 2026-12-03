package com.pulse.app.di

import android.content.Context
import androidx.room.Room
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

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PulseDatabase =
        Room.databaseBuilder(
            context,
            PulseDatabase::class.java,
            "pulse_internal.db"
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun providePulseDao(db: PulseDatabase): PulseDao = db.pulseDao()

    @Provides
    @Singleton
    fun providePreferencesManager(@ApplicationContext context: Context): PreferencesManager =
        PreferencesManager(context)
}
