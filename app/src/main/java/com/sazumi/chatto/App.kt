package com.sazumi.chatto

import android.app.Application
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okio.Buffer
import java.util.concurrent.TimeUnit

class App : Application(), SingletonImageLoader.Factory {
    val sazumi_engine by lazy { Engine(this) }

    override fun onCreate() {
        super.onCreate()
        Notifier.prepare(this)
        sazumi_engine.start()
        SyncWorker.often(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(Keyer<SealedInfo> { sazumi_info, _ -> sazumi_info.sazumi_path })
            add(Fetcher.Factory<SealedInfo> { sazumi_info, sazumi_options, _ ->
                Fetcher {
                    val sazumi_plain = Buffer().write(sazumi_engine.plainOf(sazumi_info))
                    SourceFetchResult(ImageSource(sazumi_plain, sazumi_options.fileSystem), null, DataSource.DISK)
                }
            })
            add(OkHttpNetworkFetcherFactory())
        }
        .build()
}

class SyncWorker(sazumi_context: Context, sazumi_parameters: WorkerParameters) :
    CoroutineWorker(sazumi_context, sazumi_parameters) {
    override suspend fun doWork(): Result =
        if ((applicationContext as App).sazumi_engine.sync() || runAttemptCount > 8) Result.success() else Result.retry()

    companion object {
        private val sazumi_online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun soon(sazumi_context: Context) {
            WorkManager.getInstance(sazumi_context).enqueueUniqueWork(
                "soon",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(sazumi_online).build(),
            )
        }

        fun often(sazumi_context: Context) {
            WorkManager.getInstance(sazumi_context).enqueueUniquePeriodicWork(
                "often",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(sazumi_online).build(),
            )
        }
    }
}
