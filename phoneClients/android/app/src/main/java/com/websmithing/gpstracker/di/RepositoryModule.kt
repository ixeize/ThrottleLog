package com.websmithing.gpstracker.di

import android.content.Context
import android.content.SharedPreferences
import com.websmithing.gpstracker.data.local.TripDao
import com.websmithing.gpstracker.data.repository.LocationRepository
import com.websmithing.gpstracker.data.repository.LocationRepositoryImpl
import com.websmithing.gpstracker.data.repository.SettingsRepository
import com.websmithing.gpstracker.data.repository.SettingsRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideSettingsRepository(sharedPreferences: SharedPreferences): SettingsRepository {
        return SettingsRepositoryImpl(sharedPreferences)
    }

    @Provides
    @Singleton
    fun provideLocationRepository(
        @ApplicationContext context: Context,
        tripDao: TripDao,
        settingsRepository: SettingsRepository
    ): LocationRepository {
        return LocationRepositoryImpl(context, tripDao, settingsRepository)
    }
}
