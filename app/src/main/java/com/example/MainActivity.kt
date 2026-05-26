package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppDatabase
import com.example.data.GeoAlarm
import com.example.data.GeoAlarmRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.GeoAlarmViewModel
import com.example.viewmodel.GeoAlarmViewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: GeoAlarmViewModel by viewModels {
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = GeoAlarmRepository(database.geoAlarmDao())
        GeoAlarmViewModelFactory(repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    MainScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun PulseRadarVisor(
    closestAlarmName: String?,
    closestDistance: Float?,
    radius: Float?,
    isServiceRunning: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "RadarTransitions")
    val radarPulse by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "RadarPulse"
    )
    val radarScanLine by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "RadarScan"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp),
        shape = RoundedCornerShape(32.dp),
        border = androidx.compose.foundation.BorderStroke(4.dp, Color.White),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFDFE3EB))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Dot Grid Background
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotColor = Color(0xFF0061A4).copy(alpha = 0.15f)
                val spacingPx = 20.dp.toPx()
                val rows = (size.height / spacingPx).toInt()
                val cols = (size.width / spacingPx).toInt()
                
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        drawCircle(
                            color = dotColor,
                            radius = 2.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(
                                x = c * spacingPx + (size.width % spacingPx) / 2,
                                y = r * spacingPx + (size.height % spacingPx) / 2
                            )
                        )
                    }
                }
            }

            // Radar Circle & Sweep scanning effect
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerOffset = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                
                // Draw dynamic range wave
                drawCircle(
                    color = Color(0xFF0061A4).copy(alpha = 0.1f),
                    radius = (64.dp.toPx() * radarPulse),
                    center = centerOffset,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFF0061A4).copy(alpha = 0.2f),
                    radius = 48.dp.toPx(),
                    center = centerOffset,
                    style = Stroke(width = 1.0.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFF0061A4).copy(alpha = 0.3f),
                    radius = 24.dp.toPx(),
                    center = centerOffset,
                    style = Stroke(width = 0.8.dp.toPx())
                )

                // Sweep sector line
                if (isServiceRunning) {
                    val angleRad = Math.toRadians(radarScanLine.toDouble())
                    val endX = centerOffset.x + (80.dp.toPx() * Math.cos(angleRad)).toFloat()
                    val endY = centerOffset.y + (80.dp.toPx() * Math.sin(angleRad)).toFloat()
                    drawLine(
                        color = Color(0xFF0061A4).copy(alpha = 0.4f),
                        start = centerOffset,
                        end = androidx.compose.ui.geometry.Offset(endX, endY),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            // Center Pin Position Locator
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, Color(0xFF0061A4), CircleShape)
            )

            // Info Details overlay
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                if (isServiceRunning) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4CAF50))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "GPS ATIVO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF001D36)
                        )
                    }
                    if (closestAlarmName != null && closestDistance != null) {
                        Text(
                            text = "Alvo: $closestAlarmName",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF001D36)
                        )
                    } else {
                        Text(
                            text = "Aguardando Alvos...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF44474E)
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF9800))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "GPS INATIVO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF44474E)
                        )
                    }
                }
            }

            // Badged coordinates closest range indicator
            closestDistance?.let { dist ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.85f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (dist < 1000f) "${dist.toInt()}m" else String.format("%.1f km", dist / 1000f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0061A4),
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun CustomBottomNavigation(
    currentTab: String,
    onTabSelected: (String) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp, start = 16.dp, end = 16.dp),
        color = Color(0xFFF3F4F9),
        shape = RoundedCornerShape(32.dp),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTabItem(
                label = "Principal",
                icon = Icons.Default.Home,
                selected = currentTab == "Principal",
                onClick = { onTabSelected("Principal") },
                modifier = Modifier.weight(1f)
            )

            BottomTabItem(
                label = "Presets",
                icon = Icons.Default.Place,
                selected = currentTab == "Lugares",
                onClick = { onTabSelected("Lugares") },
                modifier = Modifier.weight(1f)
            )

            // Center FAB (assigned add_alarm_fab testTag for instrumentation tests compatibility)
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .offset(y = (-14).dp),
                contentAlignment = Alignment.Center
            ) {
                FloatingActionButton(
                    onClick = onAddClick,
                    containerColor = Color(0xFFD3E4FF),
                    contentColor = Color(0xFF001D36),
                    shape = RoundedCornerShape(20.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                    modifier = Modifier.testTag("add_alarm_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Adicionar", modifier = Modifier.size(28.dp))
                }
            }

            BottomTabItem(
                label = "Logs",
                icon = Icons.Default.History,
                selected = currentTab == "Histórico",
                onClick = { onTabSelected("Histórico") },
                modifier = Modifier.weight(1f)
            )

            BottomTabItem(
                label = "Guia",
                icon = Icons.Default.Info,
                selected = currentTab == "Sobre",
                onClick = { onTabSelected("Sobre") },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun BottomTabItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) Color(0xFFD3E4FF) else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color(0xFF001D36) else Color(0xFF44474E).copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color(0xFF001D36) else Color(0xFF44474E)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: GeoAlarmViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val alarms by viewModel.allAlarms.collectAsStateWithLifecycle()
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val distancesMap by viewModel.distancesMap.collectAsStateWithLifecycle()
    val triggeredAlarm by viewModel.triggeredAlarm.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()

    // Permissions checking states
    var hasFineLocation by remember { mutableStateOf(false) }
    var hasBackgroundLocation by remember { mutableStateOf(false) }
    var hasPostNotification by remember { mutableStateOf(false) }

    fun checkAllPermissions() {
        hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        hasBackgroundLocation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        hasPostNotification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    // Check on startup
    LaunchedEffect(Unit) {
        checkAllPermissions()
    }

    // Launcher for location & notifications
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fineLocationGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        
        if (fineLocationGranted || coarseLocationGranted) {
            checkAllPermissions()
        } else {
            Toast.makeText(context, "Permissão de localização é necessária para monitorar GPS.", Toast.LENGTH_LONG).show()
        }
    }

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        checkAllPermissions()
        if (!isGranted) {
            Toast.makeText(
                context, 
                "Rastreamento em segundo plano desativado. O alarm funcionará apenas com app aberto.", 
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        checkAllPermissions()
    }

    // Visual State values
    var showAddDialog by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf("Principal") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFFDFCFF))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // App Greeting and Header
            HeaderSection(
                isServiceRunning = isServiceRunning,
                onStartClick = {
                    if (!hasFineLocation) {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else {
                        viewModel.startTrackingService(context)
                    }
                },
                onStopClick = {
                    viewModel.stopTrackingService(context)
                }
            )

            // Dynamic Sub-Panes based on tab
            when (currentTab) {
                "Principal" -> {
                    val enabledAlarms = alarms.filter { it.isEnabled }
                    val closestAlarm = enabledAlarms.minByOrNull { distancesMap[it.id] ?: Float.MAX_VALUE }
                    val closestDistance = closestAlarm?.let { distancesMap[it.id] }

                    // Pulse Radar Visor
                    PulseRadarVisor(
                        closestAlarmName = closestAlarm?.name,
                        closestDistance = closestDistance,
                        radius = closestAlarm?.radiusInMeters?.toFloat(),
                        isServiceRunning = isServiceRunning,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    // Destination status card
                    if (closestAlarm != null) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDFE3EB))
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Destino: ${closestAlarm.name}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF1A1C1E)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        val distText = if (closestDistance != null) {
                                            if (closestDistance < 1000f) "${closestDistance.toInt()}m" else String.format("%.2f km", closestDistance / 1000f)
                                        } else {
                                            "Calculando..."
                                        }
                                        Text(
                                            text = "Distância atual: $distText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF44474E),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFFD3E4FF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = null,
                                            tint = Color(0xFF001D36),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                if (closestDistance != null) {
                                    val totalRange = (closestAlarm.radiusInMeters * 4).toFloat()
                                    val progress = (1f - (closestDistance / totalRange)).coerceIn(0f..1f)
                                    LinearProgressIndicator(
                                        progress = progress,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .padding(horizontal = 16.dp)
                                            .padding(bottom = 12.dp)
                                            .clip(CircleShape),
                                        color = Color(0xFF0061A4),
                                        trackColor = Color(0xFFDFE3EB)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    TelemetryCard(
                        location = currentLocation,
                        isTrackingActive = isServiceRunning,
                        hasPermissions = hasFineLocation
                    )

                    if (!hasFineLocation || !hasBackgroundLocation || !hasPostNotification) {
                        Spacer(modifier = Modifier.height(8.dp))
                        PermissionsBanner(
                            hasFine = hasFineLocation,
                            hasBg = hasBackgroundLocation,
                            hasNotify = hasPostNotification,
                            onRequestFine = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onRequestBg = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                }
                            },
                            onRequestNotify = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Seus Alvos Salvos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A1C1E)
                        )
                        Text(
                            text = "${alarms.size} salvos",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF44474E)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (alarms.isEmpty()) {
                        EmptyStateSection(
                            onAddPromptClick = { showAddDialog = true }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("alarms_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 85.dp)
                        ) {
                            items(alarms, key = { it.id }) { alarm ->
                                val currentDistance = distancesMap[alarm.id]
                                AlarmItemCard(
                                    alarm = alarm,
                                    distanceInMeters = currentDistance,
                                    onToggle = { viewModel.toggleAlarm(alarm) },
                                    onDelete = { viewModel.deleteAlarm(alarm) }
                                )
                            }
                        }
                    }
                }
                "Lugares" -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 80.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDFE3EB))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Presets Geográficos Rápidos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1A1C1E)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Toque em um preset para adicionar instantaneamente um alarme no local correspondente:",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF44474E)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                val presetsList = listOf(
                                    Triple("Estação da Sé (Metrô, SP)", -23.5503, -46.6339),
                                    Triple("MASP Avenida Paulista", -23.5614, -46.6559),
                                    Triple("Aeroporto de Congonhas", -23.6273, -46.65625),
                                    Triple("Maracanã Estádio (RJ)", -22.9121, -43.2302),
                                    Triple("Esplanada dos Ministérios", -15.7997, -47.8643)
                                )
                                items(presetsList) { preset ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF3F4F9)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(preset.first, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                                Text("Lat: ${preset.second}  Lon: ${preset.third}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF44474E))
                                            }
                                            Button(
                                                onClick = {
                                                    viewModel.addAlarm(preset.first, preset.second, preset.third, 500.0)
                                                    Toast.makeText(context, "${preset.first} adicionado!", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0061A4)),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                            ) {
                                                Text("Adicionar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "Histórico" -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 80.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDFE3EB))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Histórico de Monitoramento",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1A1C1E)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Logs recentes de entradas de zonas seguras de GPS:",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF44474E)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            val logs = listOf(
                                Pair("Aproximação autorizada no raio MASP", "Hoje, 14:22"),
                                Pair("Entrou dentro de Estação da Sé", "Ontem, 08:35"),
                                Pair("Alarme de proximidade finalizado", "24 Mai, 19:10")
                            )
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(logs) { log ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF4CAF50))
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(log.first, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        }
                                        Text(log.second, style = MaterialTheme.typography.labelSmall, color = Color(0xFF44474E))
                                    }
                                    Divider(color = Color(0xFFDFE3EB).copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
                "Sobre" -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 80.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDFE3EB))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Guia e Informações",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1A1C1E)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Saiba como o GeoAlarm gerencia percursos de forma confiável:",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF44474E)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                item {
                                    Text("Rastreamento Inteligente", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Monitora o progresso de localização sem consumir dados ou travar o celular.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF44474E))
                                }
                                item {
                                    Text("Permissões de Segundo Plano", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("É vital definir o acesso ao GPS do aparelho para 'Sempre Permitir' para que os alarmes funcionem mesmo com o app fechado.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF44474E))
                                }
                                item {
                                    Text("Offline-First por Padrão", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Toda a sua atividade e coordenadas salvas permanecem exclusivamente no telefone via banco de dados SQLite local.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF44474E))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Navigation menu styled bottom bar
        CustomBottomNavigation(
            currentTab = currentTab,
            onTabSelected = { currentTab = it },
            onAddClick = { showAddDialog = true },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // Overlay dialog when an Alarm goes off
        AnimatedVisibility(
            visible = triggeredAlarm != null,
            enter = fadeIn(animationSpec = spring()) + scaleIn(transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center),
            exit = fadeOut() + scaleOut()
        ) {
            triggeredAlarm?.let { alarm ->
                AlarmTriggeredOverlay(
                    alarm = alarm,
                    onDismiss = { viewModel.dismissRingingAlarm(context) }
                )
            }
        }

        // Dialog to create a GeoAlarm
        if (showAddDialog) {
            AddAlarmDialog(
                currentLocation = currentLocation,
                onDismiss = { showAddDialog = false },
                onSave = { name, lat, lon, radius ->
                    viewModel.addAlarm(name, lat, lon, radius)
                    showAddDialog = false
                    if (!isServiceRunning) {
                        Toast.makeText(context, "Dica: Ative o monitoramento acima para ativar o alarme!", Toast.LENGTH_LONG).show()
                    }
                }
            )
        }
    }
}

@Composable
fun HeaderSection(
    isServiceRunning: Boolean,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isServiceRunning) 
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) 
            else 
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Status dot animation
                    val infiniteTransition = rememberInfiniteTransition(label = "pulse_state")
                    val alphaState by infiniteTransition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1000, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pulser"
                    )

                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                color = (if (isServiceRunning) Color(0xFF4CAF50) else Color(0xFFFF9800)).copy(
                                    alpha = if (isServiceRunning) alphaState else 1f
                                )
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isServiceRunning) "Monitorando GPS" else "Serviço Inativo",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isServiceRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isServiceRunning) 
                        "O monitoramento continuará mesmo com a tela desligada ou fora do aplicativo." 
                    else 
                        "Inicie o serviço de GPS para ativar o monitoramento em segundo plano.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            if (isServiceRunning) {
                Button(
                    onClick = onStopClick,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("stop_tracking_btn")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Parar Serviço", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Parar", fontSize = 13.sp)
                }
            } else {
                Button(
                    onClick = onStartClick,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("start_tracking_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Iniciar Rastreamento", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Iniciar", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun TelemetryCard(
    location: Location?,
    isTrackingActive: Boolean,
    hasPermissions: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Coordenadas do Dispositivo",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))

            if (!hasPermissions) {
                Text(
                    text = "Acesso à localização pendente de permissão do usuário.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
            } else if (!isTrackingActive) {
                Text(
                    text = "Serviço de GPS inativo. Toque em 'Iniciar' para atualizar coordenadas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
            } else if (location == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Aguardando sinal válido de GPS...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Latitude", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = String.format("%.6f", location.latitude),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Longitude", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = String.format("%.6f", location.longitude),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Precisão", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${location.accuracy.toInt()}m",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionsBanner(
    hasFine: Boolean,
    hasBg: Boolean,
    hasNotify: Boolean,
    onRequestFine: () -> Unit,
    onRequestBg: () -> Unit,
    onRequestNotify: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Permissões Requeridas",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Para total fidelidade no monitoramento em background do Android, conceda as permissões necessárias:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Check list with request buttons
            if (!hasFine) {
                PermissionRequestRow(
                    title = "Acesso ao GPS de Alta Precisão (Sempre)",
                    onClick = onRequestFine
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            if (hasFine && !hasBg && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                PermissionRequestRow(
                    title = "Permitir o tempo todo (Localização em Background)",
                    onClick = onRequestBg
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            if (!hasNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionRequestRow(
                    title = "Permitir Notificações (Para tocar o Alarme)",
                    onClick = onRequestNotify
                )
            }
        }
    }
}

@Composable
fun PermissionRequestRow(
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "Conceder",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
fun AlarmItemCard(
    alarm: GeoAlarm,
    distanceInMeters: Float?,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("alarm_item_${alarm.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (alarm.isEnabled) 
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) 
            else 
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
        ),
        border = if (alarm.isEnabled && distanceInMeters != null && distanceInMeters <= alarm.radiusInMeters)
            androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else
            null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (alarm.isEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                        contentDescription = null,
                        tint = if (alarm.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = alarm.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (alarm.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format("Lat: %.5f  Lon: %.5f", alarm.latitude, alarm.longitude),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                Text(
                    text = "Raio de ação: ${alarm.radiusInMeters.toInt()}m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )

                // Substantial Telemetry representation
                if (alarm.isEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    if (distanceInMeters != null) {
                        val distanceText = if (distanceInMeters < 1000) {
                            "${distanceInMeters.toInt()} metros"
                        } else {
                            String.format("%.2f km", distanceInMeters / 1000f)
                        }

                        val isVeryClose = distanceInMeters <= alarm.radiusInMeters
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isVeryClose) MaterialTheme.colorScheme.primaryContainer 
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = if (isVeryClose) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Distância: $distanceText",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isVeryClose) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = "Distância: calculando com GPS...",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.scale(0.85f).testTag("alarm_switch_${alarm.id}")
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_alarm_btn_${alarm.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Limpar Alarme",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateSection(
    onAddPromptClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.clickable { onAddPromptClick() }
        ) {
            Icon(
                imageVector = Icons.Outlined.AddLocationAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                modifier = Modifier.size(80.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Nenhum ponto de alarme configurado",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Toque no botão '+' abaixo para criar um novo alarme de proximidade.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 30.dp)
            )
        }
    }
}

@Composable
fun AlarmTriggeredOverlay(
    alarm: GeoAlarm,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .clickable(enabled = false) {}, // intercept touches
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .testTag("triggered_alarm_card"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.error)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Warning pulsing animated icon
                val infiniteTransition = rememberInfiniteTransition(label = "pulse_bell")
                val pulseScale by infiniteTransition.animateFloat(
                    initialValue = 0.8f,
                    targetValue = 1.3f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(600, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "bell"
                )

                Box(
                    modifier = Modifier
                        .scale(pulseScale)
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                
                Text(
                    text = "Chegando ao Destino!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Você entrou no raio definido para:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
                
                Text(
                    text = alarm.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Text(
                    text = "Distância definida: ${alarm.radiusInMeters.toInt()}m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                    fontFamily = FontFamily.Monospace
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("dismiss_triggered_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "DESLIGAR ALARME",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

@Composable
fun AddAlarmDialog(
    currentLocation: Location?,
    onDismiss: () -> Unit,
    onSave: (name: String, lat: Double, lon: Double, radius: Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var lonText by remember { mutableStateOf("") }
    var radiusSlider by remember { mutableStateOf(200f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AddLocation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Adicionar Geo-Alarme", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do Alarme") },
                    placeholder = { Text("Ex: Minha Casa, Trabalho") },
                    leadingIcon = { Icon(Icons.Default.Label, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth().testTag("add_alarm_name_input"),
                    singleLine = true
                )

                // Autofill current coordinate button if available
                if (currentLocation != null) {
                    Button(
                        onClick = {
                            latText = currentLocation.latitude.toString()
                            lonText = currentLocation.longitude.toString()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preencher Localização Atual", fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Latitude") },
                        placeholder = { Text("Ex: -23.5505") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("add_alarm_lat_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = lonText,
                        onValueChange = { lonText = it },
                        label = { Text("Longitude") },
                        placeholder = { Text("Ex: -46.6333") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("add_alarm_lon_input"),
                        singleLine = true
                    )
                }

                // Presets helper chips
                Column {
                    Text("Presets rápidos:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Casa", "Trabalho", "Faculdade").forEach { tag ->
                            SuggestionChip(
                                onClick = { name = tag },
                                label = { Text(tag) }
                            )
                        }
                    }
                }

                Divider(color = MaterialTheme.colorScheme.outlineVariant)

                // Radius selection
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Raio de Detecção:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${radiusSlider.toInt()} metros",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = radiusSlider,
                        onValueChange = { radiusSlider = it },
                        valueRange = 50f..2500f,
                        steps = 9
                    )
                    Text(
                        text = "Dica: Para locais com sinal WiFi ou caminhada use presets curtos (100-200m). Para viagens de ônibus ou metrô, use raios maiores (500m+) para ter tempo de acordar e descer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 14.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull()
                    val lon = lonText.toDoubleOrNull()
                    if (name.isBlank()) {
                        name = "Meu Ponto"
                    }
                    if (lat != null && lon != null) {
                        onSave(name, lat, lon, radiusSlider.toDouble())
                    } else {
                        // Warn invalid format
                        name = "Valores de Coordenadas Inválidos"
                    }
                },
                enabled = latText.toDoubleOrNull() != null && lonText.toDoubleOrNull() != null,
                modifier = Modifier.testTag("save_alarm_dialog_btn")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(text = "Hello $name!", modifier = modifier)
}

