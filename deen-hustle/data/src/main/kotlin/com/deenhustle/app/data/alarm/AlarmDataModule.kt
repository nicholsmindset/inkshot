package com.deenhustle.app.data.alarm

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.time.Clock

/**
 * Storage that must be readable before the user first unlocks after a reboot
 * (LOCKED_BOOT_COMPLETED): alarm settings, the scheduled plan and the alarm log. Nothing here is
 * personal — it holds prayer alarm configuration only.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DirectBootStorage

@Module
@InstallIn(SingletonComponent::class)
object AlarmDataModule {

    @Provides
    @Singleton
    @DirectBootStorage
    fun provideDirectBootDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        val deviceContext = context.createDeviceProtectedStorageContext()
        return PreferenceDataStoreFactory.create { deviceContext.preferencesDataStoreFile("alarm_settings") }
    }

    @Provides
    @Singleton
    fun provideAlarmDatabase(@ApplicationContext context: Context): AlarmDatabase =
        Room.databaseBuilder(context.createDeviceProtectedStorageContext(), AlarmDatabase::class.java, AlarmDatabase.NAME)
            .build()

    @Provides
    fun provideAlarmLogDao(db: AlarmDatabase): AlarmLogDao = db.alarmLogDao()

    @Provides
    fun provideScheduledAlarmDao(db: AlarmDatabase): ScheduledAlarmDao = db.scheduledAlarmDao()

    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.System
}
