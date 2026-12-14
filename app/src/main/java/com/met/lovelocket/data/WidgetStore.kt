package com.met.lovelocket.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.met.lovelocket.widget.LocketWidget
import io.github.jan.supabase.auth.auth
import java.io.File
import java.util.concurrent.TimeUnit

object WidgetKeys {
    val ID = stringPreferencesKey("id")
    val FROM = stringPreferencesKey("from")
    val CAPTION = stringPreferencesKey("caption")
    val AT = longPreferencesKey("at")
}

/** Keeps the newest photo from your partner on disk for the Home screen widget. */
object WidgetStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "widget_latest.jpg")

    suspend fun refresh(ctx: Context) {
        Supa.client.auth.awaitInitialization()
        if (Repo.myId() == null) {
            clear(ctx); return
        }
        val ids = GlanceAppWidgetManager(ctx).getGlanceIds(LocketWidget::class.java)
        if (ids.isEmpty()) return

        val me = Repo.me()
        val partnerName = me?.let { Repo.partnerOf(it) }?.name
        val photo = Repo.latestReceived()

        if (photo != null) {
            val shown = getAppWidgetState(ctx, PreferencesGlanceStateDefinition, ids.first())[WidgetKeys.ID]
            if (shown != photo.id || !file(ctx).exists()) {
                val tmp = File(ctx.filesDir, "widget_latest.tmp")
                tmp.writeBytes(Repo.download(photo.path))
                tmp.renameTo(file(ctx))
            }
        }
        ids.forEach { id ->
            updateAppWidgetState(ctx, id) { p ->
                if (partnerName != null) p[WidgetKeys.FROM] = partnerName else p.remove(WidgetKeys.FROM)
                if (photo != null) {
                    p[WidgetKeys.ID] = photo.id
                    p[WidgetKeys.AT] = photo.createdMillis
                    if (photo.caption != null) p[WidgetKeys.CAPTION] = photo.caption else p.remove(WidgetKeys.CAPTION)
                }
            }
        }
        LocketWidget().updateAll(ctx)
    }

    suspend fun clear(ctx: Context) {
        file(ctx).delete()
        GlanceAppWidgetManager(ctx).getGlanceIds(LocketWidget::class.java).forEach { id ->
            updateAppWidgetState(ctx, id) { it.clear() }
        }
        LocketWidget().updateAll(ctx)
    }

    /** Decodes the cached photo near [max] px, small enough for the widget's memory budget. */
    fun bitmap(ctx: Context, max: Int = 720): Bitmap? {
        val f = file(ctx)
        if (!f.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= max) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        WidgetStore.refresh(applicationContext)
        Result.success()
    } catch (e: Exception) {
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    }

    companion object {
        private val online = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /** Every 15 minutes, the shortest period Android allows for background work. */
        fun schedule(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "love-sync",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(online).build(),
            )
        }

        fun now(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "love-sync-now",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).build(),
            )
        }
    }
}
