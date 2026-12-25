package com.artemwhite.client

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.artemwhite.client.di.AppContainer
import com.artemwhite.client.platform.SharedPreferencesSettingsStorage
import com.artemwhite.client.platform.SharedPreferencesTokenStorage
import com.artemwhite.client.adapters.driving.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components { add(KtorNetworkFetcherFactory()) }
                .build()
        }

        val container = AppContainer(
            SharedPreferencesTokenStorage(applicationContext),
            SharedPreferencesSettingsStorage(applicationContext),
        )
        setContent { App(container) }
    }
}
