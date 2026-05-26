package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Database
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val isOn: Boolean = false,
    val isAutoMode: Boolean = false,
    val autoSubMode: String = "COST", // "COST" or "TIMER" or "SCHEDULE"
    val maxCostLimit: Double = 5000.0, // Limit in Syrian Pounds (SYP)
    val runDurationSec: Long = 7200, // Timer run duration in seconds (default 2 hrs)
    val offDurationSec: Long = 3600, // Timer off duration in seconds (default 1 hr)
    val timerRemainingSec: Long = 7200, // Remaining seconds of current cycle
    val timerIsOnPeriod: Boolean = true, // Currently ON or OFF in timer mode
    val schedule24h: String = "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", // 24 comma separated 0 (off) or 1 (on) corresponding to hours 0-23
    
    // Telemetry readings
    val voltage: Double = 220.0, // V
    val current: Double = 0.0, // A
    val power: Double = 0.0, // W
    val energyWh: Double = 0.0, // Wh total accumulated
    val frequency: Double = 50.0, // Hz
    val powerFactor: Double = 0.95, // PF
    
    // ESP8266 Local settings
    val espIp: String = "",
    val isConnected: Boolean = false
)

@Entity(tableName = "consumption_logs")
data class ConsumptionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val deviceId: Int,
    val deviceName: String,
    val timestamp: Long,
    val energyWh: Double,
    val costSyp: Double
)

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val deviceId: Int?,
    val deviceName: String?,
    val title: String,
    val message: String,
    val timestamp: Long,
    val isRead: Boolean = false
)

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY name ASC")
    fun getAllDevicesFlow(): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM devices")
    suspend fun getAllDevicesDirect(): List<DeviceEntity>

    @Query("SELECT * FROM devices WHERE id = :id")
    suspend fun getDeviceById(id: Int): DeviceEntity?

    @Query("SELECT * FROM devices WHERE id = :id")
    fun getDeviceByIdFlow(id: Int): Flow<DeviceEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevice(device: DeviceEntity): Long

    @Update
    suspend fun updateDevice(device: DeviceEntity)

    @Query("DELETE FROM devices WHERE id = :id")
    suspend fun deleteDevice(id: Int)
}

@Dao
interface ConsumptionLogDao {
    @Query("SELECT * FROM consumption_logs ORDER BY timestamp DESC")
    fun getAllLogsFlow(): Flow<List<ConsumptionLogEntity>>

    @Query("SELECT * FROM consumption_logs WHERE deviceId = :deviceId ORDER BY timestamp DESC")
    fun getLogsByDeviceFlow(deviceId: Int): Flow<List<ConsumptionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ConsumptionLogEntity)

    @Query("DELETE FROM consumption_logs")
    suspend fun clearLogs()
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY timestamp DESC")
    fun getAllAlertsFlow(): Flow<List<AlertEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEntity)

    @Query("UPDATE alerts SET isRead = 1")
    suspend fun markAllAsRead()

    @Query("DELETE FROM alerts")
    suspend fun clearAllAlerts()
}

@Database(entities = [DeviceEntity::class, ConsumptionLogEntity::class, AlertEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
    abstract fun logDao(): ConsumptionLogDao
    abstract fun alertDao(): AlertDao
}
