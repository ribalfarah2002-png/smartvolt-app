package com.example.data

import kotlinx.coroutines.flow.Flow

class LoadRepository(private val db: AppDatabase) {
    private val deviceDao = db.deviceDao()
    private val logDao = db.logDao()
    private val alertDao = db.alertDao()

    val allDevicesFlow: Flow<List<DeviceEntity>> = deviceDao.getAllDevicesFlow()
    val allLogsFlow: Flow<List<ConsumptionLogEntity>> = logDao.getAllLogsFlow()
    val allAlertsFlow: Flow<List<AlertEntity>> = alertDao.getAllAlertsFlow()

    suspend fun getAllDevicesDirect(): List<DeviceEntity> = deviceDao.getAllDevicesDirect()

    fun getDeviceByIdFlow(id: Int): Flow<DeviceEntity?> = deviceDao.getDeviceByIdFlow(id)

    suspend fun getDeviceById(id: Int): DeviceEntity? = deviceDao.getDeviceById(id)

    suspend fun insertDevice(device: DeviceEntity): Long = deviceDao.insertDevice(device)

    suspend fun updateDevice(device: DeviceEntity) = deviceDao.updateDevice(device)

    suspend fun deleteDevice(id: Int) = deviceDao.deleteDevice(id)

    fun getLogsByDeviceFlow(deviceId: Int): Flow<List<ConsumptionLogEntity>> = logDao.getLogsByDeviceFlow(deviceId)

    suspend fun insertLog(log: ConsumptionLogEntity) = logDao.insertLog(log)

    suspend fun clearLogs() = logDao.clearLogs()

    suspend fun insertAlert(alert: AlertEntity) = alertDao.insertAlert(alert)

    suspend fun markAllAlertsAsRead() = alertDao.markAllAsRead()

    suspend fun clearAllAlerts() = alertDao.clearAllAlerts()
}
