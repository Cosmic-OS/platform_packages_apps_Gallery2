/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.injection

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.location.Geocoder
import android.os.Build
import androidx.room.Room
import androidx.work.WorkManager
import com.cosmic.gallery.core.DefaultEventHandler
import com.cosmic.gallery.core.EditBackupManager
import com.cosmic.gallery.core.sandbox.IsolatedMetadataParser
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.MediaDistributorImpl
import com.cosmic.gallery.core.MediaHandler
import com.cosmic.gallery.core.MediaHandlerImpl
import com.cosmic.gallery.core.MediaSelector
import com.cosmic.gallery.core.MediaSelectorImpl
import com.cosmic.gallery.feature_node.data.data_source.InternalDatabase
import com.cosmic.gallery.feature_node.data.data_source.KeychainHolder
import com.cosmic.gallery.feature_node.data.data_source.migration.MIGRATION_12_13
import com.cosmic.gallery.feature_node.data.repository.MediaRepositoryImpl
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.domain.util.EventHandler
import com.cosmic.gallery.feature_node.presentation.search.SearchHelper
import com.cosmic.gallery.feature_node.presentation.search.SearchHelperImpl
import com.cosmic.gallery.core.decryption.DecryptManager
import com.cosmic.gallery.core.decryption.MediaMetadataSidecarCache
import com.cosmic.gallery.core.memory.AdaptiveDecryptConfig
import com.cosmic.gallery.core.metrics.MetricsCollector
import com.cosmic.gallery.core.memory.ByteArrayPool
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
    fun provideContentResolver(@ApplicationContext context: Context): ContentResolver =
        context.contentResolver

    @Provides
    @Singleton
    fun provideDatabase(app: Application): InternalDatabase =
        Room.databaseBuilder(app, InternalDatabase::class.java, InternalDatabase.NAME)
            .addMigrations(MIGRATION_12_13)
            .fallbackToDestructiveMigrationOnDowngrade(true)
            .fallbackToDestructiveMigration(false)
            .build()

    @Provides
    @Singleton
    fun provideKeychainHolder(@ApplicationContext context: Context): KeychainHolder =
        KeychainHolder(context)

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager =
        WorkManager.getInstance(context)

    @Provides
    @Singleton
    fun provideEventHandler(): EventHandler = DefaultEventHandler()

    @Provides
    @Singleton
    fun provideMediaDistributor(
        @ApplicationContext context: Context,
        workManager: WorkManager,
        repository: MediaRepository,
        eventHandler: EventHandler
    ): MediaDistributor = MediaDistributorImpl(context, repository, eventHandler, workManager)

    @Provides
    @Singleton
    fun provideMediaSelector(): MediaSelector = MediaSelectorImpl()

    @Provides
    @Singleton
    fun provideMediaHandler(
        @ApplicationContext context: Context,
        mediaRepository: MediaRepository,
        workManager: WorkManager,
    ): MediaHandler = MediaHandlerImpl(mediaRepository, context, workManager)

    @Provides
    @Singleton
    fun provideIsolatedMetadataParser(@ApplicationContext context: Context): IsolatedMetadataParser =
        IsolatedMetadataParser(context)

    @Provides
    @Singleton
    fun provideMediaRepository(
        @ApplicationContext context: Context,
        workManager: WorkManager,
        database: InternalDatabase,
        keychainHolder: KeychainHolder,
        geocoder: Geocoder?,
        isolatedParser: IsolatedMetadataParser,
    ): MediaRepository = MediaRepositoryImpl(context, workManager, database, keychainHolder, geocoder, isolatedParser)

    @Provides
    @Singleton
    fun provideSearchHelper(@ApplicationContext context: Context): SearchHelper = SearchHelperImpl(context)

    @Provides
    @Singleton
    fun provideGeocoder(@ApplicationContext context: Context): Geocoder? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && Geocoder.isPresent()) Geocoder(context) else null

    @Provides
    @Singleton
    fun provideDecryptManager(@ApplicationContext context: Context, metrics: MetricsCollector): DecryptManager = DecryptManager(context, metrics)

    @Provides
    @Singleton
    fun provideMediaMetadataSidecarCache(@ApplicationContext context: Context): MediaMetadataSidecarCache = MediaMetadataSidecarCache(context)

    @Provides
    @Singleton
    fun provideAdaptiveDecryptConfig(app: Application): AdaptiveDecryptConfig = AdaptiveDecryptConfig(app)

    @Provides
    @Singleton
    fun provideMetricsCollector(): MetricsCollector = MetricsCollector()

    @Provides
    @Singleton
    fun provideByteArrayPool(): ByteArrayPool = ByteArrayPool()

    @Provides
    @Singleton
    fun provideEditBackupManager(
        @ApplicationContext context: Context,
        database: InternalDatabase
    ): EditBackupManager = EditBackupManager(context, database.getEditHistoryDao())

}
