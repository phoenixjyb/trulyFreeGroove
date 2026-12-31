package com.trulyfreemusic.opengroove.youtube

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.trulyfreemusic.opengroove.library.LibraryRepository
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class YouTubeCacheCleanup(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = try {
        LibraryRepository(applicationContext).clearExpiredYouTubeMetadata()
        Result.success()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        Result.retry()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<YouTubeCacheCleanup>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "open_groove_youtube_cache_cleanup",
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
