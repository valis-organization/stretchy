package com.example.stretchy.di

import android.content.Context
import androidx.room.Room
import com.example.stretchy.database.AppDatabase
import com.example.stretchy.features.createtraining.ui.data.AutomaticBreakPreferences
import com.example.stretchy.features.datatransport.DataExporter
import com.example.stretchy.features.datatransport.DataExporterImpl
import com.example.stretchy.features.datatransport.DataImporter
import com.example.stretchy.features.datatransport.DataImporterImpl
import com.example.stretchy.features.executetraining.sound.SoundPlayer
import com.example.stretchy.repository.Repository
import com.example.stretchy.repository.RepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ApplicationModule {

    @Provides
    @Singleton
    fun provideRepository(appDatabase: AppDatabase): Repository {
        return RepositoryImpl(appDatabase)
    }

    @Provides
    @Singleton
    fun provideDataBase(@ApplicationContext context: Context): AppDatabase = Room.databaseBuilder(
        context,
        AppDatabase::class.java, AppDatabase.NAME
    ).addMigrations(AppDatabase.MIGRATION_6_7, AppDatabase.MIGRATION_7_8, AppDatabase.MIGRATION_8_9).fallbackToDestructiveMigrationFrom(true, 1, 2, 3, 4, 5).build()

    @Provides
    fun provideTrainingCompletionDao(db: AppDatabase) = db.trainingCompletionDao()

    @Provides
    @Singleton
    fun provideAutomaticBreakPreferences(@ApplicationContext context: Context): AutomaticBreakPreferences {
        return AutomaticBreakPreferences(context)
    }

    @Provides
    @Singleton
    fun provideSoundPlayer(@ApplicationContext context: Context): SoundPlayer {
        return SoundPlayer(context)
    }

    @Provides
    @Singleton
    fun provideDataImporter(repository: Repository): DataImporter {
        return DataImporterImpl(repository)
    }

    @Provides
    @Singleton
    fun provideDataExporter(repository: Repository): DataExporter {
        return DataExporterImpl(repository)
    }
}
