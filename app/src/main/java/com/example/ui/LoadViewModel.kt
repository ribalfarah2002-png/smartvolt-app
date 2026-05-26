package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

class LoadViewModel(application: Application) : AndroidViewModel(application) {

    private val db = Room.databaseBuilder(
        application,
        AppDatabase::class.java,
        "smart_load_database"
    ).build()

    private val repository = LoadRepository(db)

    // Tariff Constant: 1 kWh = 1000 SYP (1.0 SYP/Wh)
    val TARIFF_RATE_SYP_PER_KWH = 1000.0

    // Observables
    val devicesList: StateFlow<List<DeviceEntity>> = repository.allDevicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logsList: StateFlow<List<ConsumptionLogEntity>> = repository.allLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val alertsList: StateFlow<List<AlertEntity>> = repository.allAlertsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // UI state
    val activeTab = MutableStateFlow("HOME") // HOME, DEVICES, ANALYTICS, ALERTS
    val selectedDeviceId = MutableStateFlow<Int?>(null)
    
    val selectedDevice: StateFlow<DeviceEntity?> = combine(devicesList, selectedDeviceId) { list, id ->
        list.find { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Automation active states tracked by device ID
    val costLimitApplied = MutableStateFlow<Map<Int, Boolean>>(emptyMap())
    val costLimitPaused = MutableStateFlow<Map<Int, Boolean>>(emptyMap())
    
    val scheduleStartHours = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val scheduleEndHours = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val scheduleApplied = MutableStateFlow<Map<Int, Boolean>>(emptyMap())
    val schedulePaused = MutableStateFlow<Map<Int, Boolean>>(emptyMap())

    fun isCostLimitApplied(deviceId: Int): Boolean = costLimitApplied.value[deviceId] ?: false
    fun setCostLimitApplied(deviceId: Int, applied: Boolean) {
        costLimitApplied.value = costLimitApplied.value + (deviceId to applied)
    }

    fun isCostLimitPaused(deviceId: Int): Boolean = costLimitPaused.value[deviceId] ?: false
    fun setCostLimitPaused(deviceId: Int, paused: Boolean) {
        costLimitPaused.value = costLimitPaused.value + (deviceId to paused)
    }

    fun getScheduleStartHour(deviceId: Int): Int = scheduleStartHours.value[deviceId] ?: 8
    fun setScheduleStartHour(deviceId: Int, h: Int) {
        scheduleStartHours.value = scheduleStartHours.value + (deviceId to h.coerceIn(0, 23))
    }

    fun getScheduleEndHour(deviceId: Int): Int = scheduleEndHours.value[deviceId] ?: 16
    fun setScheduleEndHour(deviceId: Int, h: Int) {
        scheduleEndHours.value = scheduleEndHours.value + (deviceId to h.coerceIn(0, 23))
    }

    fun isScheduleApplied(deviceId: Int): Boolean = scheduleApplied.value[deviceId] ?: false
    fun setScheduleApplied(deviceId: Int, applied: Boolean) {
        scheduleApplied.value = scheduleApplied.value + (deviceId to applied)
    }

    fun isSchedulePaused(deviceId: Int): Boolean = schedulePaused.value[deviceId] ?: false
    fun setSchedulePaused(deviceId: Int, paused: Boolean) {
        schedulePaused.value = schedulePaused.value + (deviceId to paused)
    }

    fun updateHourlyScheduleRange(device: DeviceEntity, start: Int, end: Int) {
        viewModelScope.launch {
            val list = MutableList(24) { "0" }
            if (start <= end) {
                for (h in start..end) {
                    if (h in 0..23) list[h] = "1"
                }
            } else {
                for (h in start..23) list[h] = "1"
                for (h in 0..end) list[h] = "1"
            }
            val updatedStr = list.joinToString(",")
            val updated = device.copy(schedule24h = updatedStr)
            repository.updateDevice(updated)
        }
    }

    // Analytics Interval
    val reportIntervalSec = MutableStateFlow(60L) // Default 1 minute (60 seconds) for demonstrating
    val viewMode = MutableStateFlow("MESSAGES") // MESSAGES, CHART

    // ESP settings
    val simulateEsp = MutableStateFlow(true)
    val espConnectionStatus = MutableStateFlow("SIMULATING") // SIMULATING, OFFLINE, CONNECTED

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .build()

    // Control timers and reports
    private var lastReportTimeMs = System.currentTimeMillis()

    init {
        // Seed default devices if none exist
        viewModelScope.launch(Dispatchers.IO) {
            val list = repository.getAllDevicesDirect()
            if (list.isEmpty()) {
                val seedDevices = listOf(
                    DeviceEntity(name = "مكيف الصالون", isOn = true, power = 1800.0, current = 8.1, voltage = 220.0, energyWh = 3100.0),
                    DeviceEntity(name = "البراد", isOn = true, power = 220.0, current = 1.0, voltage = 220.0, energyWh = 450.0),
                    DeviceEntity(name = "سخان الحمام", isOn = false, power = 1500.0, current = 6.8, voltage = 220.0, energyWh = 1200.0),
                    DeviceEntity(name = "شاحن البطارية", isOn = true, power = 300.0, current = 1.4, voltage = 222.0, energyWh = 80.0)
                )
                seedDevices.forEach { repository.insertDevice(it) }
                
                // Add first seed alert
                repository.insertAlert(
                    AlertEntity(
                        deviceId = null,
                        deviceName = null,
                        title = "نظام التحكم جاهز",
                        message = "تم تهيئة تطبيق إدارة الأحمال الكهربائية بنجاح.",
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }

        // Run the main background telemetric simulation & logic loop
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                delay(2000) // Tick every 2 seconds
                val currentDevices = repository.getAllDevicesDirect()
                if (currentDevices.isEmpty()) continue

                val now = System.currentTimeMillis()
                val hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

                currentDevices.forEach { device ->
                    var updatedDevice = device

                    // 1. Check Auto Scheduling if active
                    if (updatedDevice.isAutoMode) {
                        val devId = updatedDevice.id
                        
                        // A. Cost limit automation check
                        val isCostApplied = costLimitApplied.value[devId] ?: false
                        val isCostPaused = costLimitPaused.value[devId] ?: false
                        if (isCostApplied && !isCostPaused) {
                            val costCurrent = (updatedDevice.energyWh * TARIFF_RATE_SYP_PER_KWH) / 1000.0
                            if (updatedDevice.isOn && costCurrent >= updatedDevice.maxCostLimit) {
                                updatedDevice = updatedDevice.copy(isOn = false)
                                repository.insertAlert(
                                    AlertEntity(
                                        deviceId = updatedDevice.id,
                                        deviceName = updatedDevice.name,
                                        title = "تجاوز الميزانية القصوى",
                                        message = "تم فصل الجهاز بسبب تجاوز التكلفة المحددة (${updatedDevice.maxCostLimit} ل.س). الاستهلاك الحالي: ${costCurrent.toInt()} ل.س",
                                        timestamp = now
                                    )
                                )
                            }
                        }

                        // B. Circular Schedule automation check
                        val isSchedApplied = scheduleApplied.value[devId] ?: false
                        val isSchedPaused = schedulePaused.value[devId] ?: false
                        if (isSchedApplied && !isSchedPaused) {
                            val sched = getNormalizedScheduleList(updatedDevice.schedule24h)
                            if (hourOfDay in 0..23) {
                                val minuteOfHour = Calendar.getInstance().get(Calendar.MINUTE)
                                val slotIndex = (hourOfDay * 12) + (minuteOfHour / 5)
                                val shouldBeOn = sched.getOrElse(slotIndex) { false }
                                if (updatedDevice.isOn != shouldBeOn) {
                                    updatedDevice = updatedDevice.copy(isOn = shouldBeOn)
                                    repository.insertAlert(
                                        AlertEntity(
                                            deviceId = updatedDevice.id,
                                            deviceName = updatedDevice.name,
                                            title = if (shouldBeOn) "تشغيل مجدول" else "إطفاء مجدول",
                                            message = "تم ${if (shouldBeOn) "تشغيل" else "إطفاء"} الجهاز تلقائياً بناءً على جدول الـ 24 ساعة المطور للمدى.",
                                            timestamp = now
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 2. Fetch or Mock ESP8266 Telemetry
                    if (!simulateEsp.value && updatedDevice.espIp.isNotBlank()) {
                        // Real endpoint fetch
                        try {
                            espConnectionStatus.value = "CONNECTING"
                            val request = Request.Builder()
                                .url("http://${updatedDevice.espIp}/status")
                                .build()
                            okHttpClient.newCall(request).execute().use { response ->
                                if (response.isSuccessful && response.body != null) {
                                    val jsonStr = response.body!!.string()
                                    val json = JSONObject(jsonStr)
                                    
                                    val espIsOn = json.optBoolean("state", updatedDevice.isOn)
                                    val v = json.optDouble("voltage", 220.0)
                                    val c = json.optDouble("current", if (espIsOn) 5.0 else 0.0)
                                    val p = json.optDouble("power", if (espIsOn) 1100.0 else 0.0)
                                    val freq = json.optDouble("frequency", 50.0)
                                    val pf = json.optDouble("pf", 0.95)
                                    val addedWh = (p * (2.0 / 3600.0)) // 2 seconds increment
                                    val totalWh = updatedDevice.energyWh + addedWh

                                    updatedDevice = updatedDevice.copy(
                                        isOn = espIsOn,
                                        voltage = v,
                                        current = c,
                                        power = p,
                                        frequency = freq,
                                        powerFactor = pf,
                                        energyWh = totalWh
                                    )
                                    espConnectionStatus.value = "CONNECTED"
                                } else {
                                    espConnectionStatus.value = "OFFLINE"
                                    updatedDevice = mockDeviceStep(updatedDevice)
                                }
                            }
                        } catch (e: Exception) {
                            espConnectionStatus.value = "OFFLINE"
                            updatedDevice = mockDeviceStep(updatedDevice)
                        }
                    } else {
                        espConnectionStatus.value = "SIMULATING"
                        updatedDevice = mockDeviceStep(updatedDevice)
                    }

                    // 3. Increment energy locally if simulate/fallback
                    // Already applied in mockDeviceStep for simulation

                    // 4. Save to Repository
                    repository.updateDevice(updatedDevice)

                    // Write log periodically (every 10 Wh change or so to keep timeline active)
                    if (updatedDevice.isOn && updatedDevice.power > 0) {
                        val incrementalWh = updatedDevice.power * (2.0 / 3600.0)
                        val logCost = (incrementalWh * TARIFF_RATE_SYP_PER_KWH) / 1000.0
                        repository.insertLog(
                            ConsumptionLogEntity(
                                deviceId = updatedDevice.id,
                                deviceName = updatedDevice.name,
                                timestamp = now,
                                energyWh = incrementalWh,
                                costSyp = logCost
                            )
                        )
                    }
                }

                // 5. Periodic Analytics report block removed per user request (relying on structured daily/monthly history log flow)
                lastReportTimeMs = now
            }
        }
    }

    private fun mockDeviceStep(device: DeviceEntity): DeviceEntity {
        if (!device.isOn) {
            return device.copy(
                power = 0.0,
                current = 0.0,
                voltage = 220.0 + (-2..2).random(),
                frequency = 50.0 + (-1..1).random() * 0.1
            )
        }

        // Generate lively simulated values based on name or typical values
        val baselinePower = getBaselinePower(device.name)
        val jitter = (-10..10).random().toDouble()
        val currentPower = (baselinePower + jitter).coerceAtLeast(10.0)
        
        val randomVoltage = 220.0 + (-5..5).random()
        val factor = 0.90 + (0..9).random() * 0.01 // PF: 0.90 to 0.99
        val currentAmps = currentPower / (randomVoltage * factor)
        
        val addedWh = currentPower * (2.0 / 3600.0) // 2s steps in hours
        val totalWh = device.energyWh + addedWh

        // Check for safe voltage alerts
        if (randomVoltage > 227.0) {
            // High voltage trigger alert
            viewModelScope.launch {
                repository.insertAlert(
                    AlertEntity(
                        deviceId = device.id,
                        deviceName = device.name,
                        title = "ارتفاع الجهد ⚡",
                        message = "تم رصد ارتفاع في الجهد الكهربائي للجهاز (${randomVoltage.toInt()} فولت)",
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }

        return device.copy(
            power = currentPower,
            current = currentAmps,
            voltage = randomVoltage,
            energyWh = totalWh,
            frequency = 50.0 + (-2..2).random() * 0.05,
            powerFactor = factor
        )
    }

    private fun getBaselinePower(name: String): Double {
        return when {
            name.contains("رادار") || name.contains("مكيف") || name.contains("تكييف") -> 2000.0
            name.contains("سخان") || name.contains("كيزر") -> 1500.0
            name.contains("غسالة") -> 800.0
            name.contains("براد") || name.contains("ثلاجة") -> 200.0
            name.contains("تلفزيون") || name.contains("شاشة") -> 120.0
            name.contains("مروحة") -> 60.0
            name.contains("شاحن") -> 250.0
            else -> 400.0
        }
    }

    // Interactive commands
    fun toggleDevice(device: DeviceEntity) {
        viewModelScope.launch {
            val updated = device.copy(isOn = !device.isOn)
            repository.updateDevice(updated)
            repository.insertAlert(
                AlertEntity(
                    deviceId = updated.id,
                    deviceName = updated.name,
                    title = if (updated.isOn) "تم التشغيل" else "تم الإيقاف",
                    message = "تم تغيبر حالة ${updated.name} يدوياً.",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun setDeviceMode(device: DeviceEntity, isAuto: Boolean) {
        viewModelScope.launch {
            val updated = device.copy(isAutoMode = isAuto)
            repository.updateDevice(updated)
        }
    }

    fun setDeviceAutoSubMode(device: DeviceEntity, mode: String) {
        viewModelScope.launch {
            val updated = device.copy(autoSubMode = mode)
            repository.updateDevice(updated)
        }
    }

    fun updateMaxCostLimit(device: DeviceEntity, limit: Double) {
        viewModelScope.launch {
            val updated = device.copy(maxCostLimit = limit)
            repository.updateDevice(updated)
        }
    }

    fun updateTimerDurations(device: DeviceEntity, runSec: Long, offSec: Long) {
        viewModelScope.launch {
            val updated = device.copy(
                runDurationSec = runSec,
                offDurationSec = offSec,
                timerRemainingSec = if (device.timerIsOnPeriod) runSec else offSec
            )
            repository.updateDevice(updated)
        }
    }

    fun getNormalizedScheduleList(scheduleStr: String): List<Boolean> {
        val raw = scheduleStr.split(",").map { it.trim() == "1" }
        if (raw.size == 288) return raw
        if (raw.size == 24) {
            return raw.flatMap { active -> List(12) { active } }
        }
        return List(288) { false }
    }

    fun updateHourlySchedule(device: DeviceEntity, segmentIndex: Int, isOn: Boolean) {
        viewModelScope.launch {
            val list = getNormalizedScheduleList(device.schedule24h).toMutableList()
            if (segmentIndex in 0 until 288) {
                list[segmentIndex] = isOn
                val updatedStr = list.map { if (it) "1" else "0" }.joinToString(",")
                val updated = device.copy(schedule24h = updatedStr)
                repository.updateDevice(updated)
            }
        }
    }

    fun saveFullSchedule(device: DeviceEntity, scheduleList: List<Boolean>) {
        viewModelScope.launch {
            val updatedStr = scheduleList.map { if (it) "1" else "0" }.joinToString(",")
            val updated = device.copy(schedule24h = updatedStr)
            repository.updateDevice(updated)
        }
    }

    fun clearEntireSchedule(device: DeviceEntity) {
        viewModelScope.launch {
            val updated = device.copy(schedule24h = List(288) { "0" }.joinToString(","))
            repository.updateDevice(updated)
        }
    }

    fun fillEntireSchedule(device: DeviceEntity) {
        viewModelScope.launch {
            val updated = device.copy(schedule24h = List(288) { "1" }.joinToString(","))
            repository.updateDevice(updated)
        }
    }

    fun updateDeviceEspSettings(device: DeviceEntity, ip: String) {
        viewModelScope.launch {
            val updated = device.copy(espIp = ip)
            repository.updateDevice(updated)
        }
    }

    fun addNewDevice(name: String, baselinePower: Double) {
        viewModelScope.launch {
            val newDevice = DeviceEntity(
                name = name,
                isOn = false,
                power = 0.0,
                energyWh = 0.0,
                voltage = 220.0
            )
            val dId = repository.insertDevice(newDevice)
            repository.insertAlert(
                AlertEntity(
                    deviceId = dId.toInt(),
                    deviceName = name,
                    title = "إضافة جهاز جديد",
                    message = "تم إضافة الجهاز $name بنجاح إلى شبكة التحكم بالأحمال المناسبة.",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteDevice(deviceId: Int) {
        viewModelScope.launch {
            val device = selectedDevice.value
            if (device?.id == deviceId) {
                selectedDeviceId.value = null
            }
            repository.deleteDevice(deviceId)
        }
    }

    fun setReportInterval(seconds: Long) {
        reportIntervalSec.value = seconds
    }

    fun setViewMode(mode: String) {
        viewMode.value = mode
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }

    fun clearAllAlerts() {
        viewModelScope.launch {
            repository.clearAllAlerts()
        }
    }

    fun markAllAlertsAsRead() {
        viewModelScope.launch {
            repository.markAllAlertsAsRead()
        }
    }

    private fun formatDuration(sec: Long): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) "${h}س ${m}د ${s}ث" else if (m > 0) "${m}د ${s}ث" else "${s}ث"
    }

    private fun Double.format(digits: Int) = "%.${digits}f".format(this)
}
