package com.example.lovyn.data.local

import androidx.room.TypeConverter
import com.example.lovyn.data.local.entity.LogLevel
import com.example.lovyn.data.model.CallDirection
import com.example.lovyn.data.model.CallState

class Converters {
    @TypeConverter
    fun fromLogLevel(level: LogLevel): String {
        return level.name
    }

    @TypeConverter
    fun toLogLevel(level: String): LogLevel {
        return try {
            LogLevel.valueOf(level)
        } catch (e: Exception) {
            LogLevel.INFO
        }
    }

    @TypeConverter
    fun fromCallState(value: CallState): String = value.name

    @TypeConverter
    fun toCallState(value: String): CallState = try {
        CallState.valueOf(value)
    } catch (e: Exception) {
        CallState.IDLE
    }

    @TypeConverter
    fun fromCallDirection(value: CallDirection): String = value.name

    @TypeConverter
    fun toCallDirection(value: String): CallDirection = try {
        CallDirection.valueOf(value)
    } catch (e: Exception) {
        CallDirection.INCOMING
    }
}
