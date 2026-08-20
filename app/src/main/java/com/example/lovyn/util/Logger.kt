package com.example.lovyn.util

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.lovyn.data.local.entity.LogLevel
import com.example.lovyn.data.repository.ILogRepository
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

object Logger {
    private const val MAX_LOG_SIZE_BYTES = 50 * 1024 * 1024 // Reduzido para 50MB
    private val logChannel = Channel<LogRequest>(500) // Buffer limitado
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var logCounter = 0

    init {
        scope.launch {
            val pendingLogs = mutableListOf<LogRequest>()
            while (isActive) {
                // Tenta pegar o primeiro log (bloqueante se vazio)
                val first = logChannel.receive()
                pendingLogs.add(first)
                
                // Tenta pegar mais logs que já estão no buffer (não bloqueante)
                while (pendingLogs.size < 50) {
                    val next = logChannel.tryReceive().getOrNull() ?: break
                    pendingLogs.add(next)
                }

                processLogBatch(pendingLogs)
                pendingLogs.clear()
            }
        }
    }

    private data class LogRequest(
        val context: Context,
        val message: String,
        val level: LogLevel,
        val tag: String,
        val timestamp: Long = System.currentTimeMillis()
    )

    fun log(context: Context, message: String, level: LogLevel = LogLevel.INFO, tag: String = "App") {
        logChannel.trySend(LogRequest(context.applicationContext, message, level, tag))
    }

    // Compatibility with old calls if any
    fun log(context: Context, message: String, level: Level) {
        val mappedLevel = when(level) {
            Level.INFO -> LogLevel.INFO
            Level.WARN -> LogLevel.WARN
            Level.ERROR -> LogLevel.ERROR
            Level.CHAT -> LogLevel.CHAT
        }
        log(context, message, mappedLevel)
    }

    enum class Level { INFO, WARN, ERROR, CHAT }

    // Specialized logging methods
    fun i(context: Context, tag: String, msg: String) = log(context, msg, LogLevel.INFO, tag)
    fun w(context: Context, tag: String, msg: String) = log(context, msg, LogLevel.WARN, tag)
    fun e(context: Context, tag: String, msg: String) = log(context, msg, LogLevel.ERROR, tag)
    fun chat(context: Context, msg: String) = log(context, msg, LogLevel.CHAT, "Chat")
    fun map(context: Context, msg: String) = log(context, msg, LogLevel.MAP, "Map")
    fun loc(context: Context, msg: String) = log(context, msg, LogLevel.LOCATION, "Location")
    fun net(context: Context, msg: String) = log(context, msg, LogLevel.NETWORK, "Network")
    fun feed(context: Context, title: String, msg: String) = log(context, "$title: $msg", LogLevel.INFO, "Feed")
    fun system(context: Context, msg: String) = log(context, msg, LogLevel.SYSTEM, "System")

    private suspend fun processLogBatch(requests: List<LogRequest>) {
        if (requests.isEmpty()) return
        
        val context = requests.first().context
        val repository = RepositoryProvider.getLogRepository(context)

        try {
            requests.forEach { repository.insertLog(it.level, it.tag, it.message, it.timestamp) }
        } catch (e: Exception) {
            android.util.Log.e("Logger", "Erro ao inserir logs em lote", e)
        }

        logCounter += requests.size

        // Check size and prune every 100 logs
        if (logCounter >= 100) {
            logCounter = 0
            try {
                val size = repository.estimatedSize()
                if (size > MAX_LOG_SIZE_BYTES) {
                    val count = repository.getLogCount()
                    repository.deleteOldestLogs(count / 10)
                }
            } catch (e: Exception) {}
        }
    }

    fun getAllLogs(context: Context): Flow<List<com.example.lovyn.data.local.entity.AppLogEntity>> {
        return try {
            RepositoryProvider.getLogRepository(context).getAllLogs()
        } catch (e: Exception) {
            emptyFlow()
        }
    }

    fun getLogsByLevel(context: Context, level: LogLevel): Flow<List<com.example.lovyn.data.local.entity.AppLogEntity>> {
        return try {
            RepositoryProvider.getLogRepository(context).getLogsByLevel(level)
        } catch (e: Exception) {
            emptyFlow()
        }
    }

    fun clearLogs(context: Context) {
        scope.launch {
            RepositoryProvider.getLogRepository(context).deleteAllLogs()
        }
    }

    fun getSystemInfo(context: Context): String {
        val sb = StringBuilder()
        
        // Memory Info
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        
        sb.append("--- MEMORY ---\n")
        sb.append("Total: ${memInfo.totalMem / (1024 * 1024)}MB\n")
        sb.append("Available: ${memInfo.availMem / (1024 * 1024)}MB\n")
        sb.append("Low Memory: ${memInfo.lowMemory}\n\n")

        // Permissions Info
        val permissions = arrayOf(
            android.Manifest.permission.CAMERA,
            android.Manifest.permission.RECORD_AUDIO,
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS
        )
        
        sb.append("--- PERMISSIONS ---\n")
        permissions.forEach { perm ->
            val granted = ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            sb.append("${perm.split(".").last()}: ${if (granted) "GRANTED" else "DENIED"}\n")
        }
        
        return sb.toString()
    }

    // Compatibility for UI that might still expect List<String>
    suspend fun getLogsLegacy(context: Context): List<String> {
        return withContext(Dispatchers.IO) {
            listOf("Use Flow-based getLogs instead.")
        }
    }
}
