package com.triack.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.triack.app.data.di.CachedSearchOkHttpClient
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import okhttp3.OkHttpClient

@HiltAndroidApp
class TriackApplication : Application(), SingletonImageLoader.Factory {

    @Inject
    @CachedSearchOkHttpClient
    lateinit var cachedOkHttpClient: OkHttpClient

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .crossfade(true)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { cachedOkHttpClient },
                    ),
                )
            }
            .build()
}
