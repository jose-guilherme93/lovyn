package com.example.lovyn.worker

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Tasks
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.local.entity.StatusLogEntity
import com.example.lovyn.util.MediaUtils
import com.example.lovyn.util.LocationUtils
import com.example.lovyn.util.Logger
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.firstOrNull

class StatusSyncWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        Logger.loc(applicationContext, "Worker de sincronização de status iniciado")
        val db = DatabaseProvider.getDatabase(applicationContext)
        val settings = db.settingsDao().getSettings().firstOrNull() ?: return Result.failure()
        
        val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { filter ->
            applicationContext.registerReceiver(null, filter)
        }
        val batteryLevel = batteryStatus?.let { intent ->
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            (level * 100 / scale.toFloat()).toInt()
        } ?: 0

        var latitude = 0.0
        var longitude = 0.0

        try {
            android.util.Log.d("StatusSyncWorker", "Iniciando captura de localização...")
            val fusedLocationClient = LocationServices.getFusedLocationProviderClient(applicationContext)
            
            val hasFine = androidx.core.content.ContextCompat.checkSelfPermission(
                applicationContext, android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(
                applicationContext, android.Manifest.permission.ACCESS_COARSE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            if (hasFine || hasCoarse) {
                val priority = if (hasFine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
                
                android.util.Log.d("StatusSyncWorker", "Solicitando localização atual (prioridade $priority)...")
                val locationTask = fusedLocationClient.getCurrentLocation(priority, null)
                val location = try {
                    Tasks.await(locationTask, 15, java.util.concurrent.TimeUnit.SECONDS)
                } catch (e: Exception) {
                    android.util.Log.w("StatusSyncWorker", "Timeout ou erro ao pegar localização atual: ${e.message}")
                    null
                }

                if (location != null) {
                    latitude = location.latitude
                    longitude = location.longitude
                    Logger.loc(applicationContext, "Localização obtida com sucesso via GPS")
                    android.util.Log.d("StatusSyncWorker", "Localização atual obtida: $latitude, $longitude")
                } else {
                    android.util.Log.d("StatusSyncWorker", "Tentando última localização conhecida...")
                    val lastLocationTask = fusedLocationClient.lastLocation
                    val lastLocation = try {
                        Tasks.await(lastLocationTask, 5, java.util.concurrent.TimeUnit.SECONDS)
                    } catch (e: Exception) {
                        null
                    }
                    if (lastLocation != null) {
                        latitude = lastLocation.latitude
                        longitude = lastLocation.longitude
                        Logger.loc(applicationContext, "Usando última localização conhecida")
                        android.util.Log.d("StatusSyncWorker", "Última localização obtida: $latitude, $longitude")
                    } else {
                        android.util.Log.w("StatusSyncWorker", "Nenhuma localização disponível.")
                    }
                }
            } else {
                android.util.Log.w("StatusSyncWorker", "Permissão de localização não concedida para o worker.")
            }
        } catch (e: Exception) {
            android.util.Log.e("StatusSyncWorker", "Erro crítico na captura de localização", e)
        }

        // Geofencing: Check if current location is within any saved place
        var currentPlaceName: String? = null
        var currentPlaceEmoji: String? = null
        if (latitude != 0.0 && longitude != 0.0) {
            try {
                val places = db.placeDao().getAllPlacesSync()
                for (place in places) {
                    if (LocationUtils.isPointInRadius(latitude, longitude, place.latitude, place.longitude, place.radiusMeters)) {
                        currentPlaceName = place.name
                        currentPlaceEmoji = place.emoji
                        break
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("StatusSyncWorker", "Erro ao verificar lugares", e)
            }
        }

        // Calculate location arrival time
        val lastLog = db.statusLogDao().getLatestStatus("me").firstOrNull()
        var arrivalTime: Long? = lastLog?.arrivalTime
        
        if (latitude != 0.0 && longitude != 0.0) {
            if (lastLog == null) {
                arrivalTime = System.currentTimeMillis()
            } else {
                val dist = LocationUtils.calculateDistance(latitude, longitude, lastLog.latitude, lastLog.longitude)
                if (dist > 50.0) { // Moved more than 50 meters
                    arrivalTime = System.currentTimeMillis()
                }
            }
        }

        val currentStatus = UserStatus(
            deviceName = settings.myName,
            batteryLevel = batteryLevel,
            latitude = latitude,
            longitude = longitude,
            lastUpdated = System.currentTimeMillis(),
            mood = settings.myMood,
            phrase = settings.myPhrase,
            currentPlaceName = currentPlaceName,
            currentPlaceEmoji = currentPlaceEmoji,
            onlineStatus = if (com.example.lovyn.sync.LovynSyncServer.isAppActive) "online" else "offline",
            profilePhotoBase64 = settings.myProfilePhotoPath?.let { path ->
                MediaUtils.processAndCompressProfilePhoto(path, 256)
            },
            locationArrivalTime = arrivalTime
        )

        db.statusLogDao().insertLog(StatusLogEntity(
            userId = "me",
            batteryLevel = currentStatus.batteryLevel,
            latitude = currentStatus.latitude,
            longitude = currentStatus.longitude,
            arrivalTime = arrivalTime
        ))

        // Retention Policy: Keep last 20 days of history
        val twentyDaysAgo = System.currentTimeMillis() - (20L * 24 * 60 * 60 * 1000)
        db.statusLogDao().deleteOldLogs(twentyDaysAgo)

        val addresses = listOfNotNull(
            settings.partnerIp.takeIf { it.isNotBlank() },
            settings.partnerAddress.takeIf { it.isNotBlank() }
        ).distinct()

        if (addresses.isNotEmpty()) {
            val client = com.example.lovyn.network.HttpClientProvider.getClient(applicationContext)
            try {
                var updateSuccess = false
                val tokenToUse = settings.pairingToken ?: return Result.failure()
                for (address in addresses) {
                    try {
                        val response = client.post("https://$address:8443/status_update") {
                            header("X-Pairing-Token", tokenToUse)
                            contentType(ContentType.Application.Json)
                            setBody(currentStatus)
                        }
                        if (response.status == HttpStatusCode.OK) {
                            updateSuccess = true
                            db.settingsDao().updateLastSeen(System.currentTimeMillis())
                            break
                        }
                    } catch (e: Exception) {
                        // Tentar próximo
                    }
                }
                if (!updateSuccess) return Result.retry()
            } catch (e: Exception) {
                return Result.retry()
            }
        }

        return Result.success()
    }
}
