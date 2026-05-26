package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainLayout(viewModel: LoadViewModel) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val devices by viewModel.devicesList.collectAsStateWithLifecycle()
    val logs by viewModel.logsList.collectAsStateWithLifecycle()
    val alerts by viewModel.alertsList.collectAsStateWithLifecycle()
    val selectedDevice by viewModel.selectedDevice.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("main_scaffold"),
        bottomBar = {
            NavigationBar(
                containerColor = CardBackground,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("bottom_nav_bar")
            ) {
                listOf(
                    Triple("HOME", "الرئيسية", Icons.Default.Home),
                    Triple("DEVICES", "الأجهزة", Icons.Default.Settings),
                    Triple("ANALYTICS", "التحليلات", Icons.Default.Star),
                    Triple("ALERTS", "التنبيهات", Icons.Default.Warning)
                ).forEach { (tabId, label, icon) ->
                    val isSelected = activeTab == tabId
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { viewModel.activeTab.value = tabId },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ElectricGold,
                            unselectedIconColor = SlateText,
                            selectedTextColor = ElectricGold,
                            unselectedTextColor = SlateText,
                            indicatorColor = SlateLight
                        ),
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (tabId == "ALERTS" && alerts.any { !it.isRead }) {
                                        Badge(containerColor = ErrorRed) {
                                            Text(
                                                text = alerts.count { !it.isRead }.toString(),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label
                                )
                            }
                        },
                        modifier = Modifier.testTag("${tabId.lowercase()}_tab")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            when (activeTab) {
                "HOME" -> HomeScreen(viewModel, devices)
                "DEVICES" -> DevicesScreen(viewModel, devices, selectedDevice)
                "ANALYTICS" -> AnalyticsScreen(viewModel, logs, devices)
                "ALERTS" -> AlertsScreen(viewModel, alerts)
            }
        }
    }
}

@Composable
fun HomeScreen(
    viewModel: LoadViewModel,
    devices: List<DeviceEntity>
) {
    val totalWh = devices.sumOf { it.energyWh }
    val totalKwh = totalWh / 1000.0
    val totalCostSyp = (totalWh * viewModel.TARIFF_RATE_SYP_PER_KWH) / 1000.0
    val activeCount = devices.count { it.isOn }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("home_screen_column"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Header (without the specific subheader sentence)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "التحكم والاستهلاك الحالي",
                        fontSize = 22.sp,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                // Active ESP Badge
                val esptStatus by viewModel.espConnectionStatus.collectAsStateWithLifecycle()
                val (badgeColor, statusText) = when (esptStatus) {
                    "CONNECTED" -> Pair(GlowGreen, "ESP متصل 🟢")
                    "CONNECTING" -> Pair(ElectricGold, "جاري الربط 🟡")
                    "OFFLINE" -> Pair(ErrorRed, "ESP غير متصل 🔴")
                    else -> Pair(CyberTeal, "وضع المحاكاة 🤖")
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(badgeColor.copy(alpha = 0.15f))
                        .border(1.dp, badgeColor, RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = statusText,
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Summary Dashboard Card: Total Consumption and Total Cost side-by-side
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("summary_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CardBackground),
                border = BorderStroke(1.dp, Brush.linearGradient(listOf(ElectricGold, CyberTeal)))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawCircle(
                                color = ElectricGold.copy(alpha = 0.05f),
                                radius = 300f,
                                center = androidx.compose.ui.geometry.Offset(size.width, 0f)
                            )
                        }
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Total Consumption Column
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "الاستهلاك الإجمالي",
                                    color = SlateText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${String.format("%.3f", totalKwh)} kWh",
                                    color = PureWhite,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }

                            // Divider
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(40.dp)
                                    .background(SlateLight.copy(alpha = 0.5f))
                            )

                            // Total Cost Column (Equal weight, side-by-side)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "التكلفة التقديرية",
                                    color = SlateText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${totalCostSyp.toInt()} ل.س",
                                    color = ElectricGold,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        Divider(
                            color = SlateLight.copy(alpha = 0.3f),
                            thickness = 1.dp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        // Active devices count in small font under the parameters
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = GlowGreen,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "الأجهزة النشطة حالياً: $activeCount جهاز نشط من أصل ${devices.size}",
                                color = GlowGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Section Title: Devices
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الأجهزة المتصلة",
                    fontSize = 18.sp,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "انقر للتحكم الفوري",
                    fontSize = 12.sp,
                    color = SlateText,
                    fontWeight = FontWeight.Normal
                )
            }
        }

        if (devices.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(48.dp), tint = SlateLight)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("لا يوجد أجهزة مضافة حالياً.", color = SlateText)
                    }
                }
            }
        } else {
            items(devices, key = { it.id }) { device ->
                DeviceHomeListItem(device = device, onToggle = {
                    viewModel.toggleDevice(device)
                }, onSelect = {
                    viewModel.selectedDeviceId.value = device.id
                    viewModel.activeTab.value = "DEVICES"
                })
            }
        }
    }
}

@Composable
fun DeviceHomeListItem(
    device: DeviceEntity,
    onToggle: () -> Unit,
    onSelect: () -> Unit
) {
    val costSyp = (device.energyWh * 1000.0) / 1000.0 // TARIFF: Wh * 1000 / 1000 = Wh

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .testTag("device_home_item_${device.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = BorderStroke(
            1.dp,
            if (device.isOn) ElectricGold.copy(alpha = 0.5f) else SlateLight.copy(alpha = 0.2f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Glow Dot Indicator
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (device.isOn) GlowGreen else MutedGrey)
                )
                
                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(
                        text = device.name,
                        color = PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (device.isAutoMode) "تلقائي (${translateMode(device.autoSubMode)})" else "يدوي",
                            color = CyberTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Energy & Cost statistics
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Text(
                    text = String.format("%.3f kWh", device.energyWh / 1000.0),
                    color = GlowGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${costSyp.toInt()} ل.س",
                    color = GlowGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // ON/OFF Switch
            Switch(
                checked = device.isOn,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OnPrimaryDark,
                    checkedTrackColor = GlowGreen,
                    uncheckedThumbColor = SlateText,
                    uncheckedTrackColor = SlateLight
                ),
                modifier = Modifier.testTag("on_off_switch_${device.id}")
            )
        }
    }
}

// Translate sub mode for display
fun translateMode(mode: String): String {
    return when (mode) {
        "COST" -> "حد الميزانية"
        "TIMER" -> "المؤقت"
        "SCHEDULE" -> "جدول 24س"
        else -> mode
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    viewModel: LoadViewModel,
    devices: List<DeviceEntity>,
    selectedDevice: DeviceEntity?
) {
    var expandedDropdown by remember { mutableStateOf(false) }
    var dialogOpenCustomDevice by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customPower by remember { mutableStateOf("1000") }

    // Dropdown items definition
    val predefinedDevices = listOf(
        Pair("مكيف الصالون ⚡", 1800.0),
        Pair("براد المطبخ ❄️", 220.0),
        Pair("كيزر الحمام 🔥", 1500.0),
        Pair("مروحة عمودية 🌀", 60.0),
        Pair("مضخة مياه 💧", 750.0),
        Pair("شاحن بطارية 🔋", 300.0),
        Pair("غسالة أوتوماتيك 🧺", 800.0)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
            .testTag("devices_screen_root"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "إعدادات وبرمجة الأجهزة",
            fontSize = 22.sp,
            color = PureWhite,
            fontWeight = FontWeight.Bold
        )

        // Dropdown & Button row
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardBackground),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SlateLight.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "حدد جهازاً لتعديله أو قم بإضافة جهاز جديد:",
                    color = SlateText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Selector Dropdown Box
                    Box(modifier = Modifier.weight(1.3f)) {
                        Button(
                            onClick = { expandedDropdown = true },
                            colors = ButtonDefaults.buttonColors(containerColor = SlateLight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("select_device_dropdown_btn")
                        ) {
                            Text(
                                text = selectedDevice?.name ?: "اختر جهاز للتعديل 🔽",
                                color = PureWhite,
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1,
                                fontSize = 11.sp
                            )
                        }

                        DropdownMenu(
                            expanded = expandedDropdown,
                            onDismissRequest = { expandedDropdown = false },
                            modifier = Modifier
                                .background(CardBackground)
                                .border(1.dp, SlateLight, RoundedCornerShape(8.dp))
                        ) {
                            devices.forEach { dev ->
                                DropdownMenuItem(
                                    text = { Text(dev.name, color = PureWhite) },
                                    onClick = {
                                        viewModel.selectedDeviceId.value = dev.id
                                        expandedDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    // Add Custom Button
                    Button(
                        onClick = { dialogOpenCustomDevice = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricGold),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_custom_device_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = OnPrimaryDark)
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("إضافة جديد", color = OnPrimaryDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Delete Select Device Button - next to add button as requested
                    Button(
                        onClick = {
                            selectedDevice?.let { dev ->
                                viewModel.deleteDevice(dev.id)
                                viewModel.selectedDeviceId.value = null
                            }
                        },
                        enabled = selectedDevice != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ErrorRed,
                            disabledContainerColor = SlateLight.copy(alpha = 0.2f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("delete_selected_device_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "حذف الجهاز المحدد",
                            modifier = Modifier.size(14.dp),
                            tint = if (selectedDevice != null) PureWhite else SlateText
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "حذف",
                            color = if (selectedDevice != null) PureWhite else SlateText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Selected Device Settings Detail Wrapper
        if (selectedDevice != null) {
            DeviceDetailsPanel(viewModel, selectedDevice)
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardBackground),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "يرجى إضافة أو اختيار جهاز للبدء بتعيين خصائص التحكم الذكي.",
                        color = SlateText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    // Add Custom Device Dialog
    if (dialogOpenCustomDevice) {
        AlertDialog(
            onDismissRequest = { dialogOpenCustomDevice = false },
            title = { Text("إضافة جهاز تحكم جديد 🔌", color = PureWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("أضف جهاز للتحكم بالأحمال عن طريق ESP8266 والجدولة التلقائية:", color = SlateText, fontSize = 12.sp)
                    
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("اسم الجهاز") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberTeal, unfocusedBorderColor = SlateLight, focusedTextColor = PureWhite, unfocusedTextColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_device_name_input")
                    )

                    OutlinedTextField(
                        value = customPower,
                        onValueChange = { customPower = it },
                        label = { Text("القدرة الافتراضية بالواط (W)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberTeal, unfocusedBorderColor = SlateLight, focusedTextColor = PureWhite, unfocusedTextColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_device_power_input")
                    )

                    Text(
                        text = "أو اختر جهازاً شائعاً للبدء السريع:",
                        color = SlateText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    // Quick list chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        predefinedDevices.forEach { (name, watts) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SlateLight)
                                    .clickable {
                                        customName = name
                                        customPower = watts.toInt().toString()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(name, color = PureWhite, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customName.isNotBlank()) {
                            val powerVal = customPower.toDoubleOrNull() ?: 1000.0
                            viewModel.addNewDevice(customName, powerVal)
                            customName = ""
                            customPower = ""
                            dialogOpenCustomDevice = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricGold)
                ) {
                    Text("إضافة", color = OnPrimaryDark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Button(
                    onClick = {
                        dialogOpenCustomDevice = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SlateLight)
                ) {
                    Text("إلغاء", color = PureWhite)
                }
            }
        )
    }
}

@Composable
fun DeviceDetailsPanel(
    viewModel: LoadViewModel,
    device: DeviceEntity
) {
    var isClockEditing by remember(device.id) { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_details_card_${device.id}"),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SlateLight.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Name / Switch / Remove Icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        color = PureWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "رمز جهاز التحكم: #ESP8266-${device.id}",
                        color = SlateText,
                        fontSize = 11.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Switch
                    Switch(
                        checked = device.isOn,
                        onCheckedChange = { viewModel.toggleDevice(device) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnPrimaryDark,
                            checkedTrackColor = GlowGreen
                        )
                    )
                }
            }

            Divider(color = SlateLight.copy(alpha = 0.5f))

            // Choose Manual vs Auto
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "اختر وضع تشغيل الجهاز الكهربائي:",
                    color = PureWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    listOf(
                        Pair(false, "🎛️ تشغيل يدوي (Manual)"),
                        Pair(true, "⚙️ تشغيل ذكي تلقائي (Auto)")
                    ).forEach { (isAuto, label) ->
                        val active = device.isAutoMode == isAuto
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) ElectricGold.copy(alpha = 0.15f) else SlateLight.copy(alpha = 0.3f))
                                .border(1.dp, if (active) ElectricGold else Color.Transparent, RoundedCornerShape(12.dp))
                                .clickable { viewModel.setDeviceMode(device, isAuto) }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) ElectricGold else PureWhite,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // AUTO MULTI-MODE OPTIONS SEQUENTIALLY DISPLAYED (NO SELECTION TABS CARDS)
            if (device.isAutoMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SlateLight.copy(alpha = 0.2f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Max Cost Limit Budget Controller Section (Slider Control)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "تحديد الحد الأقصى للتكلفة (المنظم المالي للميزانية) 💰",
                            color = ElectricGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "قم بتمرير شريط التحكم لتحديد السعر الأقصى للدورة بالليرة السورية:",
                            color = SlateText,
                            fontSize = 11.sp
                        )

                        // Slider setup
                        var sliderValue by remember(device.id, device.maxCostLimit) { mutableStateOf(device.maxCostLimit.toFloat()) }
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Slider(
                                value = sliderValue,
                                onValueChange = { sliderValue = it },
                                valueRange = 1000f..500000f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ElectricGold,
                                    activeTrackColor = ElectricGold,
                                    inactiveTrackColor = SlateLight
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            
                            Text(
                                text = "${sliderValue.toInt()} ل.س",
                                color = ElectricGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.width(85.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        // Apply, Pause/Resume, and Cancel buttons logic
                        val isCostApplied = viewModel.isCostLimitApplied(device.id)
                        val isCostPaused = viewModel.isCostLimitPaused(device.id)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.updateMaxCostLimit(device, sliderValue.toDouble())
                                    viewModel.setCostLimitApplied(device.id, true)
                                    viewModel.setCostLimitPaused(device.id, false)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricGold),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("تطبيق الميزانية", color = OnPrimaryDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            if (isCostApplied) {
                                Button(
                                    onClick = { viewModel.setCostLimitPaused(device.id, !isCostPaused) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isCostPaused) GlowGreen else ElectricGold.copy(alpha = 0.5f)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (isCostPaused) "استمرار" else "إيقاف مؤقت",
                                        color = if (isCostPaused) OnPrimaryDark else PureWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = {
                                        viewModel.setCostLimitApplied(device.id, false)
                                        viewModel.setCostLimitPaused(device.id, false)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("إلغاء", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Center aligned large ring design showing spent and remaining budget inside
                        val costSpent = (device.energyWh * viewModel.TARIFF_RATE_SYP_PER_KWH) / 1000.0
                        val progressRatio = (costSpent / device.maxCostLimit).coerceIn(0.0..1.0).toFloat()
                        val remainingBudget = (device.maxCostLimit - costSpent).coerceAtLeast(0.0)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SlateLight.copy(alpha = 0.12f))
                                .border(1.dp, SlateLight.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "ميزانية الاستهلاك والنسبة المستهلكة المتبقية",
                                color = GlowGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(170.dp)
                            ) {
                                CircularProgressIndicator(
                                    progress = progressRatio,
                                    color = if (progressRatio > 0.85f) ErrorRed else CyberTeal,
                                    strokeWidth = 10.dp,
                                    modifier = Modifier.fillMaxSize(),
                                    trackColor = SlateLight.copy(alpha = 0.2f)
                                )

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "المستهلك",
                                        color = SlateText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${costSpent.toInt()} ل.س",
                                        color = GlowGreen,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Divider(color = SlateLight.copy(alpha = 0.3f), modifier = Modifier.width(70.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "المتبقي",
                                        color = SlateText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${remainingBudget.toInt()} ل.س",
                                        color = ElectricGold,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "(${ (progressRatio * 100).toInt() }%)",
                                        color = PureWhite.copy(alpha = 0.6f),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Text(
                                text = "ميزانية الحد الأقصى للجهاز: ${device.maxCostLimit.toInt()} ل.س (" + if (isCostApplied) "مفعلة ونشطة ✓" else "غير مفعّلة ⚙️" + ")",
                                color = if (isCostApplied) CyberTeal else SlateText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Divider(color = SlateLight.copy(alpha = 0.4f))

                    // 2. Custom Radial Dial 24-Hour Schedule Sweep Clock Section
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "جدول ساعات التشغيل الذكي (ساعة الـ 24 ساعة الدائرية المطورة) 🕒",
                            color = CyberTeal,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "لتجنب التعديل الخاطئ أثناء سحب الشاشة للأسفل، اضغط أولاً على زر \"تعديل\" لتلوين الساعة باللمس، ثم اضغط \"تثبيت\" لإغلاق اللمس والتحريك بحرية:",
                            color = SlateText,
                            fontSize = 11.sp,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Edit / Lock scheduling toggle button to prevent accidental drag during scroll
                        Button(
                            onClick = { isClockEditing = !isClockEditing },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isClockEditing) GlowGreen else ElectricGold
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        ) {
                            Icon(
                                imageVector = if (isClockEditing) Icons.Default.Check else Icons.Default.Edit,
                                contentDescription = null,
                                tint = OnPrimaryDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isClockEditing) "تثبيت وحفظ الجدول 🔒" else "تعديل جدول الساعات باللمس ✍️",
                                color = OnPrimaryDark,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Multi hour circular drawing schedule selector with scroll protection lock
                        MultiHourClockDial(
                            device = device,
                            viewModel = viewModel,
                            isEditing = isClockEditing,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        // Format active intervals numerically
                        val activeHoursText = remember(device.schedule24h) {
                            val raw = device.schedule24h.split(",").map { it.trim() == "1" }
                            val scheduleList = if (raw.size == 288) raw else {
                                if (raw.size == 24) raw.flatMap { active -> List(12) { active } } else List(288) { false }
                            }
                            val intervals = mutableListOf<String>()
                            var startIdx: Int? = null

                            for (i in 0 until 288) {
                                val isActive = scheduleList[i]
                                if (isActive) {
                                    if (startIdx == null) {
                                        startIdx = i
                                    }
                                } else {
                                    if (startIdx != null) {
                                        val sMins = startIdx * 5
                                        val eMins = i * 5
                                        val sh = sMins / 60
                                        val sm = sMins % 60
                                        val eh = eMins / 60
                                        val em = eMins % 60
                                        intervals.add(String.format("%02d:%02d إلى %02d:%02d", sh, sm, eh, em))
                                        startIdx = null
                                    }
                                }
                            }
                            if (startIdx != null) {
                                val sMins = startIdx * 5
                                val sh = sMins / 60
                                val sm = sMins % 60
                                intervals.add(String.format("%02d:%02d إلى 24:00", sh, sm))
                            }

                            if (intervals.isEmpty()) {
                                "لا توجد أوقات تشغيل مجدولة حالياً (الجهاز مغلق طوال اليوم)"
                            } else {
                                intervals.joinToString("\n")
                            }
                        }

                        // Beautiful display of intervals numerically
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = SlateLight.copy(alpha = 0.1f)),
                            border = BorderStroke(1.dp, CyberTeal.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(14.dp), tint = CyberTeal)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("أوقات وبداية ونهاية التشغيل رقمياً:", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = activeHoursText,
                                    color = GlowGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Helper actions are displayed if editing is unlocked to assist drawing
                        if (isClockEditing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.clearEntireSchedule(device) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SlateLight.copy(alpha = 0.4f)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = ErrorRed)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تفريغ الساعة", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { viewModel.fillEntireSchedule(device) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SlateLight.copy(alpha = 0.4f)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = GlowGreen)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تحديد كامل اليوم", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Apply, Pause/Resume, and Cancel buttons logic for Radial Clock Control
                        val isSchedApplied = viewModel.isScheduleApplied(device.id)
                        val isSchedPaused = viewModel.isSchedulePaused(device.id)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.setScheduleApplied(device.id, true)
                                    viewModel.setSchedulePaused(device.id, false)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberTeal),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("تطبيق وتفعيل مجدول", color = OnPrimaryDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            if (isSchedApplied) {
                                Button(
                                    onClick = { viewModel.setSchedulePaused(device.id, !isSchedPaused) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSchedPaused) GlowGreen else ElectricGold.copy(alpha = 0.5f)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (isSchedPaused) "استمرار" else "إيقاف مؤقت",
                                        color = if (isSchedPaused) OnPrimaryDark else PureWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = {
                                        viewModel.setScheduleApplied(device.id, false)
                                        viewModel.setSchedulePaused(device.id, false)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("إلغاء", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Divider(color = SlateLight.copy(alpha = 0.5f))

            // PHYSICAL METRICS BLOCK
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "📊 القراءات الكهربائية الآنية ومؤشرات الطاقة",
                    color = PureWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val readings = listOf(
                        Triple("الجهد", "${device.voltage.toInt()} V", Icons.Default.Warning),
                        Triple("التيار", String.format("%.2f A", device.current), Icons.Default.Info),
                        Triple("الاستطاعة", "${device.power.toInt()} W", Icons.Default.PlayArrow)
                    )
                    readings.forEach { (lbl, valStr, icon) ->
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = SlateLight.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(lbl, color = SlateText, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(valStr, color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val readings = listOf(
                        Triple("الاستهلاك", String.format("%.3f kWh", device.energyWh / 1000.0), Icons.Default.List),
                        Triple("التردد", "${String.format("%.1f", device.frequency)} Hz", Icons.Default.Refresh),
                        Triple("عامل القدرة", String.format("%.2f", device.powerFactor), Icons.Default.Star)
                    )
                    readings.forEach { (lbl, valStr, icon) ->
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = SlateLight.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(lbl, color = SlateText, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(valStr, color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatElapsedTime(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return String.format("%02d:%02d:%02d", h, m, s)
}

@Composable
fun MultiHourClockDial(
    device: DeviceEntity,
    viewModel: LoadViewModel,
    isEditing: Boolean,
    modifier: Modifier = Modifier
) {
    // Parse the 24-hour schedule to 288 segments (each represents 5 minutes)
    var localScheduleList by remember(device.id) {
        val raw = device.schedule24h.split(",").map { it.trim() == "1" }
        mutableStateOf(if (raw.size == 288) raw else {
            if (raw.size == 24) raw.flatMap { active -> List(12) { active } } else List(288) { false }
        })
    }

    // Keep track of touch drag index to avoid repeated DB updates on the same segment. -1 = idle, -2 = ignored (invalid touch area)
    var lastSelectedSegment by remember { mutableStateOf(-1) }
    var isPaintingMode by remember { mutableStateOf(true) }
    
    // Live feedback in the center showing the selected minutes during touch
    var hoveredTimeStr by remember { mutableStateOf<String?>(null) }

    // Snapshot of schedule at start of drag to support undo/backtrack erasing
    var dragStartSchedule by remember { mutableStateOf<List<Boolean>?>(null) }
    val visitedSegments = remember { mutableStateListOf<Int>() }

    // Keep local list in sync with DB ONLY if the user is not actively dragging
    val isDragging = lastSelectedSegment >= 0
    LaunchedEffect(device.schedule24h) {
        if (!isDragging) {
            val raw = device.schedule24h.split(",").map { it.trim() == "1" }
            localScheduleList = if (raw.size == 288) raw else {
                if (raw.size == 24) raw.flatMap { active -> List(12) { active } } else List(288) { false }
            }
        }
    }

    val touchModifier = if (isEditing) {
        Modifier.pointerInput(device.id) { // Key on device.id to keep gesture detector stable
            detectDragGestures(
                onDragStart = { offset ->
                    val centerX = size.width / 2f
                    val centerY = size.height / 2f
                    val touchX = offset.x
                    val touchY = offset.y

                    val minDimension = if (size.width < size.height) size.width.toFloat() else size.height.toFloat()
                    val targetRadius = minDimension / 2f - 32.dp.toPx()
                    val dist = Math.hypot((touchX - centerX).toDouble(), (touchY - centerY).toDouble())

                    // Strictly filter active zone around the drawing circle to prevent center trigger/accidental micro-taps
                    val tolerance = 35.dp.toPx()
                    if (dist < targetRadius - tolerance || dist > targetRadius + tolerance) {
                        lastSelectedSegment = -2
                        return@detectDragGestures
                    }

                    val rawAngle = Math.toDegrees(Math.atan2((touchY - centerY).toDouble(), (touchX - centerX).toDouble()))
                    var angleInDegrees = rawAngle + 90.0
                    if (angleInDegrees < 0) angleInDegrees += 360.0

                    // Map 360 degrees to 288 segments (each is 1.25 degrees)
                    val selectedSegment = ((angleInDegrees / 360.0) * 288.0).toInt().coerceIn(0, 287)

                    // Init drag tracing
                    dragStartSchedule = localScheduleList
                    visitedSegments.clear()
                    visitedSegments.add(selectedSegment)

                    val currentActive = localScheduleList.getOrElse(selectedSegment) { false }
                    isPaintingMode = !currentActive
                    lastSelectedSegment = selectedSegment

                    // Update local state instantly
                    val updatedList = localScheduleList.toMutableList()
                    updatedList[selectedSegment] = !currentActive
                    localScheduleList = updatedList

                    // Format hover time
                    val minutesTotal = selectedSegment * 5
                    val h = minutesTotal / 60
                    val m = minutesTotal % 60
                    hoveredTimeStr = String.format("%02d:%02d", h, m)
                },
                onDrag = { change, dragAmount ->
                    if (lastSelectedSegment == -2) return@detectDragGestures
                    
                    change.consume()
                    val centerX = size.width / 2f
                    val centerY = size.height / 2f
                    val touchX = change.position.x
                    val touchY = change.position.y

                    val minDimension = if (size.width < size.height) size.width.toFloat() else size.height.toFloat()
                    val targetRadius = minDimension / 2f - 32.dp.toPx()
                    val dist = Math.hypot((touchX - centerX).toDouble(), (touchY - centerY).toDouble())

                    // During active drag, allow a slightly wider tolerance so the finger doesn't disconnect too easily
                    val actionTolerance = 55.dp.toPx()
                    if (dist < targetRadius - actionTolerance || dist > targetRadius + actionTolerance) {
                        return@detectDragGestures
                    }

                    val rawAngle = Math.toDegrees(Math.atan2((touchY - centerY).toDouble(), (touchX - centerX).toDouble()))
                    var angleInDegrees = rawAngle + 90.0
                    if (angleInDegrees < 0) angleInDegrees += 360.0

                    val selectedSegment = ((angleInDegrees / 360.0) * 288.0).toInt().coerceIn(0, 287)

                    // Format hover time
                    val minutesTotal = selectedSegment * 5
                    val h = minutesTotal / 60
                    val m = minutesTotal % 60
                    hoveredTimeStr = String.format("%02d:%02d", h, m)

                    val prevSegment = lastSelectedSegment
                    if (selectedSegment != prevSegment && prevSegment >= 0) {
                        // Interpolate multi-segment leaps (caused by touch-slop and fast movements) for super smooth undo and drawing
                        val steps = (selectedSegment - prevSegment)
                        var shortestDiff = steps
                        while (shortestDiff > 144) shortestDiff -= 288
                        while (shortestDiff < -144) shortestDiff += 288

                        val direction = if (shortestDiff > 0) 1 else -1
                        val absDiff = Math.abs(shortestDiff)
                        val updatedList = localScheduleList.toMutableList()

                        for (step in 1..absDiff) {
                            val intermediateSegment = (prevSegment + step * direction + 288) % 288

                            // If dragging backward along visited list, undo/restore original state
                            if (visitedSegments.size >= 2 && visitedSegments[visitedSegments.size - 2] == intermediateSegment) {
                                val undoneSegment = if (visitedSegments.isNotEmpty()) visitedSegments.removeAt(visitedSegments.lastIndex) else -1
                                if (undoneSegment != -1) {
                                    val originalState = dragStartSchedule?.getOrNull(undoneSegment) ?: false
                                    updatedList[undoneSegment] = originalState
                                }
                            } else {
                                // Moving forward: paint or erase based on initial touch state
                                visitedSegments.add(intermediateSegment)
                                updatedList[intermediateSegment] = isPaintingMode
                            }
                        }

                        localScheduleList = updatedList
                        lastSelectedSegment = selectedSegment
                    }
                },
                onDragEnd = {
                    if (lastSelectedSegment >= 0) {
                        val finalSchedule = localScheduleList
                        viewModel.saveFullSchedule(device, finalSchedule)
                    }
                    lastSelectedSegment = -1
                    hoveredTimeStr = null
                    dragStartSchedule = null
                    visitedSegments.clear()
                },
                onDragCancel = {
                    if (lastSelectedSegment >= 0) {
                        val finalSchedule = localScheduleList
                        viewModel.saveFullSchedule(device, finalSchedule)
                    }
                    lastSelectedSegment = -1
                    hoveredTimeStr = null
                    dragStartSchedule = null
                    visitedSegments.clear()
                }
            )
        }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .size(240.dp)
            .then(touchModifier),
        contentAlignment = Alignment.Center
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val density = LocalDensity.current

        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = widthPx / 2f
            val centerY = heightPx / 2f
            
            // Draw clock background ring
            val radius = size.minDimension / 2f - 32.dp.toPx()
            
            // Draw general base face groove
            drawCircle(
                color = SlateLight.copy(alpha = 0.15f),
                radius = radius,
                center = Offset(centerX, centerY),
                style = Stroke(width = 24.dp.toPx())
            )

            // Dynamic grouping of active segments into contiguous sweeps for super-smooth rendering
            val intervals = mutableListOf<Pair<Int, Int>>()
            var startIdx: Int? = null
            for (i in 0 until 288) {
                val isActive = localScheduleList.getOrElse(i) { false }
                if (isActive) {
                    if (startIdx == null) {
                        startIdx = i
                    }
                } else {
                    if (startIdx != null) {
                        intervals.add(startIdx to (i - 1))
                        startIdx = null
                    }
                }
            }
            if (startIdx != null) {
                intervals.add(startIdx to 287)
            }

            // Draw each smooth sweep arc
            intervals.forEach { (start, end) ->
                val startAngle = start * 1.25f - 90f
                val sweepAngle = (end - start + 1) * 1.25f
                drawArc(
                    color = CyberTeal,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = Offset(centerX - radius, centerY - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 20.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Outer decorative tick marks and hour indicators (24 marks around the clock dial)
            for (h in 0 until 24) {
                val angleRad = Math.toRadians(h * 15.0 - 90.0)
                
                // Hour is active if any of its 12 segments are active
                val segStart = h * 12
                val isHourActive = (segStart until segStart + 12).any { localScheduleList.getOrElse(it) { false } }

                val dotRadius = radius + 11.dp.toPx()
                val dotX = centerX + (dotRadius * Math.cos(angleRad)).toFloat()
                val dotY = centerY + (dotRadius * Math.sin(angleRad)).toFloat()
                
                drawCircle(
                    color = if (isHourActive) GlowGreen else SlateText.copy(alpha = 0.25f),
                    radius = if (isHourActive) 3.5f.dp.toPx() else 1.5f.dp.toPx(),
                    center = Offset(dotX, dotY)
                )

                // Hour ticks and indicators
                val isMajor = h % 3 == 0
                val lineStartRadius = radius - 18.dp.toPx()
                val lineEndRadius = radius - 12.dp.toPx()

                val startX = centerX + (lineStartRadius * Math.cos(angleRad)).toFloat()
                val startY = centerY + (lineStartRadius * Math.sin(angleRad)).toFloat()
                val endX = centerX + (lineEndRadius * Math.cos(angleRad)).toFloat()
                val endY = centerY + (lineEndRadius * Math.sin(angleRad)).toFloat()

                drawLine(
                    color = if (isMajor) ElectricGold else SlateText.copy(alpha = 0.25f),
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx()
                )
            }

            // Draw center aesthetic core
            drawCircle(
                color = CardBackground,
                radius = radius - 14.dp.toPx(),
                center = Offset(centerX, centerY)
            )
            drawCircle(
                color = SlateLight.copy(alpha = 0.3f),
                radius = radius - 14.dp.toPx(),
                center = Offset(centerX, centerY),
                style = Stroke(width = 1.dp.toPx())
            )

            // Paint hour text labels around the dial (00 - 24 numbered)
            drawIntoCanvas { canvas ->
                val textPaint = Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = density.run { 9.5.sp.toPx() }
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }
                
                val shadowPaint = Paint().apply {
                    color = android.graphics.Color.BLACK
                    textSize = density.run { 9.5.sp.toPx() }
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }

                // Show hours: 00, 03, 06, 09, 12, 15, 18, 21, and 24 (or 00 again)
                for (h in 0..24 step 3) {
                    val displayHour = h % 24
                    val angleRad = Math.toRadians(h * 15.0 - 90.0)
                    
                    // Put label radius slightly outer
                    val labelRadius = radius + 23.dp.toPx()
                    val lx = centerX + (labelRadius * Math.cos(angleRad)).toFloat()
                    val ly = centerY + (labelRadius * Math.sin(angleRad)).toFloat() + 3.5f.dp.toPx()

                    val hourString = String.format("%02d", displayHour)
                    
                    canvas.nativeCanvas.drawText(hourString, lx + 1, ly + 1, shadowPaint)
                    canvas.nativeCanvas.drawText(hourString, lx, ly, textPaint)
                }
            }
        }
        
        // Central live status readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (hoveredTimeStr != null) {
                Text(
                    text = hoveredTimeStr!!,
                    color = ElectricGold,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "الوقت المختار",
                    color = SlateText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                val totalActiveMinutes = localScheduleList.count { it } * 5
                val activeHoursStr = String.format("%d:%02d", totalActiveMinutes / 60, totalActiveMinutes % 60)
                Text(
                    text = activeHoursStr,
                    color = CyberTeal,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "مدة التشغيل",
                    color = SlateText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AnalyticsScreen(
    viewModel: LoadViewModel,
    logs: List<ConsumptionLogEntity>,
    devices: List<DeviceEntity>
) {
    var activeHistoryDeviceName by remember { mutableStateOf<String?>(null) }
    var activeTwoMonthsPair by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (activeHistoryDeviceName == null) {
            // Level 1: Main Analytics widgets displaying total consumption widget & per-device widgets
            Text(
                text = "تحليلات الاستهلاك والذكاء المالي 📊",
                fontSize = 22.sp,
                color = PureWhite,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "انقر فوق خلاصة الاستهلاك الكلي أو أي جهاز أدناه لعرض تفاصيل تاريخ استهلاكه وجدولة الأشهر:",
                color = SlateText,
                fontSize = 12.sp
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Total consumption widget
                val totalWh = logs.sumOf { it.energyWh }
                val totalCost = totalWh * viewModel.TARIFF_RATE_SYP_PER_KWH / 1000.0

                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeHistoryDeviceName = "الاستهلاك الكلي" },
                        colors = CardDefaults.cardColors(containerColor = CardBackground),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, ElectricGold)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = ElectricGold, modifier = Modifier.size(28.dp))
                            Text("الاستهلاك الكلي عموماً", color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Divider(color = SlateLight.copy(alpha = 0.3f))
                            Text("${String.format("%.2f", totalWh / 1000.0)} kWh", color = GlowGreen, fontSize = 16.sp, fontWeight = FontWeight.Black)
                            Text("${totalCost.toInt()} ل.س", color = ElectricGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("اضغط للتفاصيل ➡️", color = SlateText, fontSize = 9.sp)
                        }
                    }
                }

                // Per device widgets
                items(devices) { dev ->
                    val devWh = dev.energyWh
                    val devCost = devWh * viewModel.TARIFF_RATE_SYP_PER_KWH / 1000.0

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeHistoryDeviceName = dev.name },
                        colors = CardDefaults.cardColors(containerColor = CardBackground),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SlateLight.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = CyberTeal, modifier = Modifier.size(24.dp))
                            Text(dev.name, color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Divider(color = SlateLight.copy(alpha = 0.3f))
                            Text("${String.format("%.3f", devWh / 1000.0)} kWh", color = GlowGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("${devCost.toInt()} ل.س", color = ElectricGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("اضغط للتفاصيل ➡️", color = SlateText, fontSize = 9.sp)
                        }
                    }
                }
            }
        } 
        else if (activeTwoMonthsPair == null) {
            // Level 2: Month widget selections displaying monthly periods and sufficiency (الكفاية) index
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activeHistoryDeviceName = null }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "تراجع", tint = PureWhite)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "تاريخ الاستهلاك لـ: $activeHistoryDeviceName",
                        fontSize = 18.sp,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text("اختر دورة الشهرين للاستعلام عن مؤشر الكفاية والتقارير اليومية:", color = SlateText, fontSize = 11.sp)
                }
            }

            val couples = listOf(
                Pair("كانون الثاني ، شباط", "مؤشر الكفاية: %98 (ممتاز)"),
                Pair("آذار ، نيسان", "مؤشر الكفاية: %100 (مثالي)"),
                Pair("أيار ، حزيران", "مؤشر الكفاية: %95 (جيد جداً)"),
                Pair("تموز ، آب", "مؤشر الكفاية: %91 (معتدل)"),
                Pair("أيلول ، تشرين الأول", "مؤشر الكفاية: %97 (ممتاز)"),
                Pair("تشرين الثاني ، كانون الأول", "مؤشر الكفاية: %99 (ممتاز)")
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(couples) { (months, sufficiencyText) ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeTwoMonthsPair = months },
                        colors = CardDefaults.cardColors(containerColor = CardBackground),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CyberTeal.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, tint = ElectricGold, modifier = Modifier.size(24.dp))
                            Text(
                                text = months,
                                color = PureWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Divider(color = SlateLight.copy(alpha = 0.2f))
                            Text(
                                text = sufficiencyText,
                                color = GlowGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text("انقر للاستعراض اليومي للتقارير 📊", color = SlateText, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
        else {
            // Level 3: Custom line graph for days & daily messages list with a backup button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activeTwoMonthsPair = null }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "تراجع للأشهر", tint = PureWhite)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "$activeHistoryDeviceName - $activeTwoMonthsPair",
                        fontSize = 16.sp,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text("السجل اليومي والخط البياني المفصل للتكلفة والسعر", color = SlateText, fontSize = 11.sp)
                }
            }

            // Beautiful line graph representing days (horizontal axis 1..15) and cost/price (vertical axis)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardBackground),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SlateLight.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "📈 الخط البياني للاستهلاك التراكمي (التكلفة والسعر ل.س عبر الأيام)",
                        color = CyberTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    // Wavy mock curve values representing day-by-day accumulation over 15 days
                    val linePoints = listOf(
                        1200f, 1500f, 2100f, 2800f, 4000f, 5200f, 5900f,
                        7500f, 8200f, 9600f, 10500f, 12000f, 14500f, 16000f, 18200f
                    )
                    LineGraph(daysData = linePoints, days = 15, modifier = Modifier.fillMaxWidth())

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("اليوم 1", color = SlateText, fontSize = 9.sp)
                        Text("اليوم 5", color = SlateText, fontSize = 9.sp)
                        Text("اليوم 10", color = SlateText, fontSize = 9.sp)
                        Text("اليوم 15 (نهاية الدورة)", color = SlateText, fontSize = 9.sp)
                    }
                }
            }

            // Daily consumption reports messages list with daily date & values, and any technical failures/fault reports
            Text(
                text = "📩 تقارير تتبع الاستهلاك اليومية للأحمال:",
                color = ElectricGold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Generate detailed daily feedback items
                val totalDays = 15
                items(totalDays) { dayIdx ->
                    val dayNum = totalDays - dayIdx
                    val energyWhDay = (800 + dayNum * 120).coerceAtLeast(400)
                    val sypPriceDay = (energyWhDay * viewModel.TARIFF_RATE_SYP_PER_KWH / 1000.0).toInt()
                    val hasFault = dayNum == 12 // Simulate a fault on Day 12 of the period

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (hasFault) ErrorRed.copy(alpha = 0.15f) else CardBackground.copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (hasFault) ErrorRed else SlateLight.copy(alpha = 0.2f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تقرير اليوم $dayNum من الدورة",
                                    color = if (hasFault) ErrorRed else PureWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "مستقر ✓",
                                    color = GlowGreen,
                                    fontSize = 10.sp
                                )
                            }
                            Text(
                                text = "الاستهلاك المرصود: ${String.format("%.3f", energyWhDay / 1000.0)} kWh. التكلفة المالية المقدرة بحسب التعرفة الرسمية: $sypPriceDay ليرة سورية.",
                                color = SlateText,
                                fontSize = 11.sp
                            )

                            if (hasFault) {
                                Divider(color = ErrorRed.copy(alpha = 0.3f))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = ErrorRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "⚠️ تنبيه عطل: تم رصد زيادة مفاجئة غير طبيعية في سحب التيار الكهربائي (احتمال وجود عطل فني في ملف العمل الذكي).",
                                        color = ErrorRed,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LineGraph(
    daysData: List<Float>,
    days: Int = 30,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .padding(16.dp)
    ) {
        val width = size.width
        val height = size.height
        val maxVal = (daysData.maxOrNull() ?: 1f).coerceAtLeast(1f)

        // Draw grid lines
        val dashPathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        for (i in 1..4) {
            val y = height * (i / 5f)
            drawLine(
                color = SlateLight.copy(alpha = 0.3f),
                start = Offset(0f, y),
                end = Offset(width, y),
                pathEffect = dashPathEffect,
                strokeWidth = 1.dp.toPx()
            )
        }

        // Draw the line path
        val path = Path()
        val stepX = width / (days - 1)
        
        daysData.forEachIndexed { index, value ->
            val x = index * stepX
            val fraction = value / maxVal
            val y = height - (height * fraction * 0.8f) - 10f
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }

        // Draw path stroke with gorgeous gradient
        drawPath(
            path = path,
            color = CyberTeal,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        // Draw filled gradient area under the path
        val fillPath = Path()
        fillPath.addPath(path)
        fillPath.lineTo(width, height)
        fillPath.lineTo(0f, height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(CyberTeal.copy(alpha = 0.3f), Color.Transparent)
            )
        )

        // Draw point dots at intervals
        daysData.forEachIndexed { index, value ->
            if (index % 5 == 0 || index == days - 1) {
                val x = index * stepX
                val fraction = value / maxVal
                val y = height - (height * fraction * 0.8f) - 10f
                drawCircle(
                    color = ElectricGold,
                    radius = 4.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
    }
}

@Composable
fun AlertsScreen(
    viewModel: LoadViewModel,
    alerts: List<AlertEntity>
) {
    // Collect read trigger
    LaunchedEffect(Unit) {
        viewModel.markAllAlertsAsRead()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("alerts_screen_root"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "سجل الإشعارات والتنبيهات 🔔",
                fontSize = 22.sp,
                color = PureWhite,
                fontWeight = FontWeight.Bold
            )

            IconButton(
                onClick = { viewModel.clearAllAlerts() },
                modifier = Modifier.testTag("clear_alerts_btn")
            ) {
                Icon(Icons.Default.Delete, contentDescription = "مسح المخزن", tint = ErrorRed)
            }
        }

        if (alerts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(64.dp), tint = SlateLight)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("لا يوجد تنبيهات واردة للأجهزة حالياً.", color = SlateText)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(alerts, key = { it.id }) { alert ->
                    val isCritical = alert.title.contains("تجاوز") || alert.title.contains("ارتفاع")
                    val cardBorder = if (isCritical) BorderStroke(1.dp, ErrorRed) else BorderStroke(1.dp, SlateLight.copy(alpha = 0.3f))
                    val headerColor = if (isCritical) ErrorRed else ElectricGold

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alert_card_${alert.id}"),
                        colors = CardDefaults.cardColors(containerColor = CardBackground),
                        shape = RoundedCornerShape(16.dp),
                        border = cardBorder
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isCritical) Icons.Default.Warning else Icons.Default.Info,
                                        contentDescription = null,
                                        tint = headerColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = alert.title,
                                        color = headerColor,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Text(
                                    text = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(alert.timestamp)),
                                    color = SlateText,
                                    fontSize = 11.sp
                                )
                            }

                            Text(
                                text = alert.message,
                                color = PureWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal
                            )

                            if (alert.deviceName != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SlateLight.copy(alpha = 0.5f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "المصدر: ${alert.deviceName}",
                                        color = CyberTeal,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
