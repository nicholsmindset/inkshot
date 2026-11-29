package com.deenhustle.app.data.muis

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class MuisModule {
    @Binds
    abstract fun bindMuisAssetSource(impl: AndroidMuisAssetSource): MuisAssetSource
}
