package com.example.lovyn.ui.screens

import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.model.MovementState
import com.example.lovyn.data.model.TrackingMode
import com.example.lovyn.data.model.StayEvent
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.GeocoderUtils
import com.example.lovyn.util.LocationUtils
import com.example.lovyn.util.Logger
import com.google.android.gms.location.*
import org.osmdroid.util.GeoPoint
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.annotation.VisibleForTesting
import java.util.Calendar

class MapViewModel(application: Application) : AndroidViewModel(application) {
    private val userRepository = RepositoryProvider.getUserRepository(application)
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val statusLogDao = RepositoryProvider.getStatusLogDao(application)
    private val placeDao = RepositoryProvider.getPlaceDao(application)
    @VisibleForTesting
    var fusedLocationClient: FusedLocationProviderClient? = null
        internal set

    init {
        fusedLocationClient = try {
            LocationServices.getFusedLocationProviderClient(getApplication())
        } catch (e: Throwable) {
            null
        }
    }
    private val activityRecognitionClient: ActivityRecognitionClient? by lazy {
        try {
            ActivityRecognition.getClient(getApplication())
        } catch (e: Throwable) {
            null
        }
    }

    val settings = settingsRepository.getGlobalSettings()

    val myStatus: StateFlow<UserStatus?> = statusLogDao.getLatestStatus("me")
        .map { log ->
            log?.let {
                UserStatus(
                    latitude = it.latitude,
                    longitude = it.longitude,
                    batteryLevel = it.batteryLevel,
                    lastUpdated = it.timestamp,
                    movementState = it.movementState?.let { s -> 
                        try { MovementState.valueOf(s.uppercase()) } catch(e: Exception) { MovementState.STATIONARY }
                    } ?: MovementState.STATIONARY
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _currentMovementState = MutableStateFlow(MovementState.STATIONARY)
    val currentMovementState: StateFlow<MovementState> = _currentMovementState.asStateFlow()

    private val _syncStatus = MutableStateFlow("idle")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private var lastLocation: Location? = null
    private var activityCheckCount = 0

    private var batchQueue = mutableListOf<UserStatus>()
    private var batchFlushJob: kotlinx.coroutines.Job? = null
    private var lowBatteryJob: kotlinx.coroutines.Job? = null
    private var hasLowBatteryBeenNotified = false

    val partnerBatchVersion: StateFlow<Int> = userRepository.observePartnerBatchVersion()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val partnerStatus: StateFlow<UserStatus?> = userRepository.observePartnerStatus("partner")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val partnerPath: StateFlow<List<GeoPoint>> = statusLogDao.getLogsForUser("partner")
        .map { logs ->
            val twentyFourHoursAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
            logs.filter { it.timestamp >= twentyFourHoursAgo }
                .sortedBy { it.timestamp }
                .map { GeoPoint(it.latitude, it.longitude) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedPlaces: StateFlow<List<com.example.lovyn.data.local.entity.PlaceEntity>> = placeDao.getAllPlaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _myTimeline = MutableStateFlow<List<StayEvent>>(emptyList())
    val myTimeline: StateFlow<List<StayEvent>> = _myTimeline.asStateFlow()

    private val _partnerTimeline = MutableStateFlow<List<StayEvent>>(emptyList())
    val partnerTimeline: StateFlow<List<StayEvent>> = _partnerTimeline.asStateFlow()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { location ->
                updateMovementState(location)
                updateLocationLocally(location)
            }
        }
    }

    private fun updateMovementState(location: Location) {
        val previous = lastLocation
        if (previous != null) {
            val distance = LocationUtils.calculateDistance(
                previous.latitude, previous.longitude,
                location.latitude, location.longitude
            )
            val timeDelta = location.time - previous.time
            val newState = LocationUtils.detectMovementState(distance, timeDelta)

            if (newState != _currentMovementState.value) {
                _currentMovementState.value = newState
                Logger.loc(getApplication(), "Mudança de estado de movimento: $newState")
                startLocationUpdates()
            }
        }
        lastLocation = location
    }

    private val activityReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (ActivityRecognitionResult.hasResult(intent)) {
                val result = ActivityRecognitionResult.extractResult(intent) ?: return
                val activity = result.mostProbableActivity
                if (activity.confidence >= 75) {
                    val mapped = when (activity.type) {
                        DetectedActivity.STILL -> MovementState.BACKGROUND_STATIONARY
                        DetectedActivity.IN_VEHICLE -> MovementState.DRIVING
                        DetectedActivity.ON_FOOT, DetectedActivity.WALKING, DetectedActivity.RUNNING, DetectedActivity.ON_BICYCLE -> MovementState.WALKING
                        else -> null
                    }
                    if (mapped != null && mapped != _currentMovementState.value) {
                        _currentMovementState.value = mapped
                        Logger.loc(getApplication(), "ActivityRecognition: Estado=$mapped")
                        startLocationUpdates()
                    }
                }
            }
        }
    }

    private val activityPendingIntent: PendingIntent by lazy {
        val intent = Intent(getApplication(), activityReceiver.javaClass)
        intent.action = "com.example.lovyn.ACTIVITY_RECOGNITION"
        PendingIntent.getBroadcast(
            getApplication(),
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun startLocationUpdates() {
        val trackingModeStr = settings.value.trackingMode
        val trackingMode = try { TrackingMode.valueOf(trackingModeStr) } catch(e: Exception) { TrackingMode.BALANCED }
        
        val baseInterval = when (trackingMode) {
            TrackingMode.MAXIMUM_ACCURACY -> 5000L
            TrackingMode.BALANCED -> 15000L
            TrackingMode.MAXIMUM_BATTERY -> 60000L
        }

        val adaptiveInterval = when (_currentMovementState.value) {
            MovementState.STATIONARY -> baseInterval * 4
            MovementState.WALKING -> baseInterval
            MovementState.DRIVING -> baseInterval / 2
            MovementState.BACKGROUND_STATIONARY -> baseInterval * 10
        }

        Logger.loc(getApplication(), "Iniciando atualizações: Modo=$trackingMode, Estado=${_currentMovementState.value}, Intervalo=${adaptiveInterval}ms")
        
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, adaptiveInterval)
            .setMinUpdateDistanceMeters(when(_currentMovementState.value) {
                MovementState.STATIONARY -> 20f
                MovementState.WALKING -> 5f
                else -> 10f
            })
            .build()
        
        try {
            fusedLocationClient?.removeLocationUpdates(locationCallback)
            fusedLocationClient?.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            e.printStackTrace()
        } catch (e: Exception) {
            Logger.e(getApplication(), "Location", "Erro ao iniciar atualizações: ${e.message}")
        }

        startActivityRecognition()
        startLowBatteryMonitoring()
    }

    fun stopLocationUpdates() {
        try {
            fusedLocationClient?.removeLocationUpdates(locationCallback)
        } catch (e: Exception) {
            Logger.e(getApplication(), "Location", "Erro ao parar atualizações: ${e.message}")
        }
        stopBatchFlush()
        stopActivityRecognition()
        stopLowBatteryMonitoring()
    }

    private fun startActivityRecognition() {
        try {
            val filter = IntentFilter("com.example.lovyn.ACTIVITY_RECOGNITION")
            val flags = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) Context.RECEIVER_NOT_EXPORTED else 0
            getApplication<Application>().registerReceiver(activityReceiver, filter, flags)
            activityRecognitionClient?.requestActivityUpdates(30_000, activityPendingIntent)
        } catch (e: SecurityException) {
            Logger.w(getApplication(), "ActivityRecognition", "Permissão negada: ${e.message}")
        } catch (e: Exception) {
            Logger.e(getApplication(), "ActivityRecognition", "Erro: ${e.message}")
        }
    }

    private fun stopActivityRecognition() {
        try {
            getApplication<Application>().unregisterReceiver(activityReceiver)
            activityRecognitionClient?.removeActivityUpdates(activityPendingIntent)
        } catch (e: Exception) {
            // Ignore if already unregistered
        }
    }

    private fun startBatchFlush() {
        stopBatchFlush()
        batchFlushJob = viewModelScope.launch {
            while (currentCoroutineContext().isActive) {
                kotlinx.coroutines.delay(30_000)
                flushBatchQueue()
            }
        }
    }

    private fun stopBatchFlush() {
        batchFlushJob?.cancel()
        batchFlushJob = null
    }

    private fun flushBatchQueue() {
        if (batchQueue.isEmpty()) return
        viewModelScope.launch {
            val statusesToSend = batchQueue.toList()
            batchQueue.clear()
            val currentSettings = settings.value
            val ip = currentSettings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
            if (ip.isNotBlank()) {
                _syncStatus.value = "syncing"
                try {
                    userRepository.updateStatusBatch(ip, statusesToSend)
                    _syncStatus.value = "idle"
                    Logger.loc(getApplication(), "Batch flush: ${statusesToSend.size} localizações enviadas")
                } catch (e: Exception) {
                    Logger.e(getApplication(), "Batch", "Falha no flush em lote: ${e.message}")
                    batchQueue.addAll(0, statusesToSend)
                    _syncStatus.value = "error"
                }
            }
        }
    }

    private fun updateLocationLocally(location: Location) {
        Logger.loc(getApplication(), "Nova localização capturada: ${location.latitude}, ${location.longitude}")
        viewModelScope.launch {
            val status = UserStatus(
                latitude = location.latitude,
                longitude = location.longitude,
                lastUpdated = System.currentTimeMillis(),
                movementState = _currentMovementState.value
            )
            
            statusLogDao.insertLog(com.example.lovyn.data.local.entity.StatusLogEntity(
                userId = "me",
                latitude = status.latitude,
                longitude = status.longitude,
                batteryLevel = 0,
                timestamp = status.lastUpdated,
                movementState = status.movementState.name
            ))

            val currentSettings = settings.value
            val ip = currentSettings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
            if (ip.isNotBlank()) {
                if (partnerBatchVersion.value >= 2) {
                    batchQueue.add(status)
                    if (batchQueue.size >= 50) {
                        flushBatchQueue()
                    } else {
                        startBatchFlush()
                    }
                } else {
                    userRepository.updateStatus(ip, status)
                }
            }
        }
    }

    private fun startLowBatteryMonitoring() {
        stopLowBatteryMonitoring()
        hasLowBatteryBeenNotified = false
        lowBatteryJob = viewModelScope.launch {
            while (isActive) {
                checkLowBattery()
                kotlinx.coroutines.delay(60_000)
            }
        }
    }

    private fun stopLowBatteryMonitoring() {
        lowBatteryJob?.cancel()
        lowBatteryJob = null
        hasLowBatteryBeenNotified = true
    }

    private fun checkLowBattery() {
        try {
            val batteryManager = getApplication<Application>().getSystemService(Application.BATTERY_SERVICE) as? android.os.BatteryManager ?: return
            val batteryLevel = batteryManager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val currentMode = try { TrackingMode.valueOf(settings.value.trackingMode) } catch(e: Exception) { TrackingMode.BALANCED }

            if (batteryLevel <= 15 && currentMode != TrackingMode.MAXIMUM_BATTERY && !hasLowBatteryBeenNotified) {
                hasLowBatteryBeenNotified = true
                Logger.loc(getApplication(), "Bateria baixa ($batteryLevel%): Alterando para MAXIMUM_BATTERY")
                viewModelScope.launch {
                    settings.value?.let {
                        settingsRepository.updateSettings(it.copy(trackingMode = "MAXIMUM_BATTERY"))
                    }
                }
                startLocationUpdates()
            }

            if (batteryLevel > 20) {
                hasLowBatteryBeenNotified = false
            }
        } catch (e: Exception) {
            Logger.e(getApplication(), "Battery", "Erro ao verificar bateria: ${e.message}")
        }
    }

    fun refreshPartnerStatus() {
        viewModelScope.launch {
            val currentSettings = settings.value
            val ip = currentSettings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
            if (ip.isNotBlank()) {
                userRepository.fetchPartnerStatus(ip)
                
                // Also fetch last 24h history to fill gaps
                val twentyFourHoursAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
                userRepository.fetchPartnerLocationHistory(ip, twentyFourHoursAgo)
            }
        }
    }

    fun addPlace(name: String, emoji: String, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            placeDao.insertPlace(
                com.example.lovyn.data.local.entity.PlaceEntity(name = name, emoji = emoji, latitude = latitude, longitude = longitude)
            )
        }
    }
    
    fun deletePlace(place: com.example.lovyn.data.local.entity.PlaceEntity) {
        viewModelScope.launch {
            placeDao.deletePlace(place)
        }
    }

    fun loadMyTimeline(daysAgo: Int = 0) {
        viewModelScope.launch {
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            calendar.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val startTime = calendar.timeInMillis
            val endTime = startTime + (24 * 60 * 60 * 1000)

            val logs = statusLogDao.getLogsInRange("me", startTime, endTime)
            val places = placeDao.getAllPlacesSync()
            
            _myTimeline.value = generateTimeline(logs, places)
        }
    }

    fun loadPartnerTimeline(daysAgo: Int = 0) {
        viewModelScope.launch {
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            calendar.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val startTime = calendar.timeInMillis
            val endTime = startTime + (24 * 60 * 60 * 1000)

            // Try to sync from partner if we're looking at today's history
            if (daysAgo == 0) {
                settings.value?.let { s ->
                    val ip = listOfNotNull(s.partnerIp, s.partnerAddress).firstOrNull { it.isNotBlank() }
                    if (ip != null) {
                        userRepository.fetchPartnerLocationHistory(ip, startTime)
                    }
                }
            }

            val logs = statusLogDao.getLogsInRange("partner", startTime, endTime)
            val places = placeDao.getAllPlacesSync()
            
            _partnerTimeline.value = generateTimeline(logs, places)
        }
    }

    private suspend fun generateTimeline(logs: List<com.example.lovyn.data.local.entity.StatusLogEntity>, places: List<com.example.lovyn.data.local.entity.PlaceEntity>): List<StayEvent> {
        if (logs.isEmpty()) return emptyList()
        
        val sortedLogs = logs.sortedBy { it.timestamp }
        val timeline = mutableListOf<StayEvent>()
        
        var currentStay: StayEvent? = null
        
        for (log in sortedLogs) {
            val place = places.find { 
                LocationUtils.isPointInRadius(log.latitude, log.longitude, it.latitude, it.longitude, it.radiusMeters)
            }
            
            val emoji = place?.emoji ?: "📍"
            val placeName = if (place != null) {
                place.name
            } else {
                // Use Geocoder for unknown locations
                GeocoderUtils.getAddressName(getApplication(), log.latitude, log.longitude)
            }
            
            if (currentStay == null) {
                currentStay = StayEvent(placeName, emoji, log.timestamp, null, log.latitude, log.longitude)
            } else if (currentStay.placeName != placeName) {
                // Changed place
                timeline.add(currentStay.copy(endTime = log.timestamp))
                currentStay = StayEvent(placeName, emoji, log.timestamp, null, log.latitude, log.longitude)
            }
        }
        
        currentStay?.let { timeline.add(it) }
        return timeline.reversed() // Most recent first
    }
}
