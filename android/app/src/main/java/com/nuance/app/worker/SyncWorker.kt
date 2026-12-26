package com.nuance.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.nuance.app.NuanceApplication

class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? NuanceApplication ?: return Result.success()
        val outcome = app.container.repository.syncNow()
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }
}
