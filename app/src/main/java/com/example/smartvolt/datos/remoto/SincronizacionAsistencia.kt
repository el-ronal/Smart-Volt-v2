package com.example.smartvolt.datos.remoto

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.smartvolt.BuildConfig
import java.util.concurrent.TimeUnit

internal object SincronizacionAsistencia {
    private val conConexion = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun iniciar(context: Context) {
        if (BuildConfig.ASISTENCIA_API_URL.isEmpty()) return
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "smartvolt-respaldo-sincronizacion",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<EnviarMarcacionesWorker>(15, TimeUnit.MINUTES)
                .setConstraints(conConexion)
                .build()
        )
        programar(context)
    }

    fun programar(context: Context) {
        if (BuildConfig.ASISTENCIA_API_URL.isEmpty()) return
        WorkManager.getInstance(context).enqueueUniqueWork(
            "smartvolt-sincronizar-marcaciones",
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<EnviarMarcacionesWorker>().setConstraints(conConexion).build()
        )
    }

    fun sincronizarAhora(context: Context) {
        if (BuildConfig.ASISTENCIA_API_URL.isEmpty()) return
        WorkManager.getInstance(context).enqueueUniqueWork(
            "smartvolt-sincronizar-marcaciones",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<EnviarMarcacionesWorker>().setConstraints(conConexion).build()
        )
    }

}
