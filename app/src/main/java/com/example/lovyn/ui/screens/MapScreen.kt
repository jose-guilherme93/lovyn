package com.example.lovyn.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.DashPathEffect
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import com.example.lovyn.data.model.MovementState
import com.example.lovyn.data.model.StayEvent
import kotlinx.coroutines.launch
import java.util.Date
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.data.local.entity.PlaceEntity
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.ui.theme.LovePink
import com.example.lovyn.ui.theme.PastelPurple
import com.example.lovyn.util.LocationUtils
import com.example.lovyn.util.MapUtils
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    partnerLatLng: UserStatus?,
    onBack: () -> Unit = {},
    viewModel: MapViewModel = viewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val myStatus by viewModel.myStatus.collectAsState()
    val partnerStatus = partnerLatLng ?: viewModel.partnerStatus.collectAsState().value
    val partnerPath by viewModel.partnerPath.collectAsState()
    val savedPlaces by viewModel.savedPlaces.collectAsState()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    
    var hasActivityPermission by remember {
        mutableStateOf(
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    var mapType by remember { mutableStateOf(TileSourceFactory.MAPNIK) }
    var followMode by remember { mutableStateOf(0) } // 0: None, 1: Me, 2: Partner
    var initialCenterDone by remember { mutableStateOf(false) }
    var showConnectionLine by remember { mutableStateOf(true) }
    var showAddPlaceDialog by remember { mutableStateOf(false) }

    val mapView = remember { MapView(context) }
    val partnerMarker = remember { 
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
    }

    val syncStatus by viewModel.syncStatus.collectAsState()
    val partnerBatchVersion by viewModel.partnerBatchVersion.collectAsState()

    val partnerPoint = if (partnerStatus != null && (partnerStatus.latitude != 0.0 || partnerStatus.longitude != 0.0)) {
        GeoPoint(partnerStatus.latitude, partnerStatus.longitude)
    } else null

    // Animate Partner Marker
    LaunchedEffect(partnerPoint) {
        partnerPoint?.let { 
            if (partnerMarker.position.latitude != 0.0) {
                MapUtils.animateMarker(mapView, partnerMarker, it)
            } else {
                partnerMarker.position = it
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { permissions ->
            hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                hasActivityPermission = permissions[Manifest.permission.ACTIVITY_RECOGNITION] == true
            }
        }
    )
    
    var selectedMarkerType by remember { mutableStateOf(0) } // 0: None, 1: Me, 2: Partner

    LaunchedEffect(Unit) {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            permissions.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        
        launcher.launch(permissions.toTypedArray())
        viewModel.refreshPartnerStatus()
    }

    DisposableEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            viewModel.startLocationUpdates()
        }
        onDispose {
            viewModel.stopLocationUpdates()
        }
    }

    val scaffoldState = rememberBottomSheetScaffoldState(
        bottomSheetState = rememberStandardBottomSheetState(
            initialValue = SheetValue.PartiallyExpanded
        )
    )
    val scope = rememberCoroutineScope()

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetContent = {
            if (selectedMarkerType == 2 || selectedMarkerType == 0) {
                PartnerDetailsSheet(
                    partnerStatus = partnerStatus,
                    myStatus = myStatus,
                    partnerName = settings?.partnerName ?: "Parceiro",
                    timeline = viewModel.partnerTimeline.collectAsState().value,
                    onHistoryDaySelect = { daysAgo -> viewModel.loadPartnerTimeline(daysAgo) },
                    syncStatus = syncStatus,
                    batchVersion = partnerBatchVersion
                )
            } else {
                MyDetailsSheet(
                    myStatus = myStatus,
                    timeline = viewModel.myTimeline.collectAsState().value,
                    onHistoryDaySelect = { daysAgo -> viewModel.loadMyTimeline(daysAgo) }
                )
            }
        },
        sheetPeekHeight = 240.dp,
        sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        sheetContainerColor = MaterialTheme.colorScheme.surface
    ) { innerPadding ->
        Box(modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)) {
            if (hasLocationPermission) {
                OsmMapView(
                    myStatus = myStatus,
                    partnerStatus = partnerStatus,
                    partnerPath = partnerPath,
                    savedPlaces = savedPlaces,
                    settings = settings,
                    mapType = mapType,
                    followMode = followMode,
                    showConnectionLine = showConnectionLine,
                    initialCenterDone = initialCenterDone,
                    mapView = mapView,
                    partnerMarker = partnerMarker,
                    onFollowReset = { followMode = 0 },
                    onInitialCenterDone = { initialCenterDone = true },
                    onMarkerClick = { type -> 
                        selectedMarkerType = type
                        if (type != 0) {
                            scope.launch {
                                scaffoldState.bottomSheetState.expand() 
                            }
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Permissão de localização necessária para o mapa.")
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = {
                        launcher.launch(arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ))
                    }) {
                        Text("Conceder Permissão")
                    }
                }
            }

            // Overlay Controls
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                // Back Button
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Right Side Controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .padding(bottom = 260.dp), // Adjust for peek height
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                // Refresh Partner Button
                FloatingActionButton(
                    onClick = { viewModel.refreshPartnerStatus() },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Atualizar Parceiro"
                    )
                }

                // Add Place Button
                FloatingActionButton(
                    onClick = { showAddPlaceDialog = true },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddLocation,
                        contentDescription = "Adicionar Lugar"
                    )
                }

                // Map Type Toggle
                FloatingActionButton(
                    onClick = {
                        mapType = when (mapType) {
                            TileSourceFactory.MAPNIK -> TileSourceFactory.USGS_SAT
                            TileSourceFactory.USGS_SAT -> TileSourceFactory.USGS_TOPO
                            else -> TileSourceFactory.MAPNIK
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = "Tipo de Mapa"
                    )
                }
                
                // Toggle Connection Line
                FloatingActionButton(
                    onClick = { showConnectionLine = !showConnectionLine },
                    containerColor = if (showConnectionLine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (showConnectionLine) Icons.Default.Link else Icons.Default.LinkOff,
                        contentDescription = "Linha de Conexão"
                    )
                }

                // Focus Me Button
                FloatingActionButton(
                    onClick = { followMode = 1 },
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "Focar em Mim"
                    )
                }

                // Focus Partner Button
                FloatingActionButton(
                    onClick = { followMode = 2 },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Focar Parceiro"
                    )
                }
            }
        }

        val currentMyStatus = myStatus
        if (showAddPlaceDialog && currentMyStatus != null) {
            AddPlaceDialog(
                myLatitude = currentMyStatus.latitude,
                myLongitude = currentMyStatus.longitude,
                onDismiss = { showAddPlaceDialog = false },
                onConfirm = { name, emoji, lat, lon ->
                    viewModel.addPlace(name, emoji, lat, lon)
                    showAddPlaceDialog = false
                }
            )
        }
    }
}

@Composable
fun AddPlaceDialog(
    myLatitude: Double,
    myLongitude: Double,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📍") }
    var useMyLocation by remember { mutableStateOf(true) }
    var latitude by remember { mutableStateOf(myLatitude) }
    var longitude by remember { mutableStateOf(myLongitude) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar Novo Lugar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do Lugar (ex: Casa, Trabalho)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it },
                    label = { Text("Emoji") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = useMyLocation, onCheckedChange = { 
                        useMyLocation = it 
                        if (it) {
                            latitude = myLatitude
                            longitude = myLongitude
                        }
                    })
                    Text("Usar minha localização atual")
                }
                
                if (!useMyLocation) {
                    Text("Lat: ${String.format("%.6f", latitude)}, Lon: ${String.format("%.6f", longitude)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name, emoji, latitude, longitude) },
                enabled = name.isNotBlank()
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
fun MyDetailsSheet(
    myStatus: UserStatus?,
    timeline: List<StayEvent>,
    onHistoryDaySelect: (Int) -> Unit
) {
    val formatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var selectedDay by remember { mutableStateOf(0) }
    
    LaunchedEffect(Unit) {
        onHistoryDaySelect(0)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(
            text = "Meu Status",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Activity & Place
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(myStatus?.currentPlaceEmoji ?: "📍", fontSize = 24.sp)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = myStatus?.currentPlaceName ?: "Em movimento",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val movementText = when(myStatus?.movementState) {
                    MovementState.WALKING -> "Caminhando"
                    MovementState.DRIVING -> "Dirigindo"
                    MovementState.STATIONARY -> "Parado"
                    MovementState.BACKGROUND_STATIONARY -> "Em repouso"
                    null -> "Em movimento"
                }
                Text(
                    text = movementText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Histórico de hoje",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Day Selector
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(21) { day ->
                FilterChip(
                    selected = selectedDay == day,
                    onClick = { 
                        selectedDay = day
                        onHistoryDaySelect(day)
                    },
                    label = { Text(if (day == 0) "Hoje" else "$day d atrás") }
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Timeline
        if (timeline.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                Text("Nenhum registro para este dia", color = Color.Gray)
            }
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(timeline) { event ->
                    TimelineItem(event, formatter)
                }
            }
        }
    }
}

@Composable
fun TimelineItem(event: StayEvent, formatter: SimpleDateFormat) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(formatter.format(Date(event.startTime)), style = MaterialTheme.typography.labelSmall)
            Box(modifier = Modifier.width(2.dp).height(20.dp).background(Color.LightGray))
            Text(event.endTime?.let { formatter.format(Date(it)) } ?: "Agora", style = MaterialTheme.typography.labelSmall)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Card(
            modifier = Modifier.weight(1.0f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(event.emoji, fontSize = 20.sp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(event.placeName, fontWeight = FontWeight.Bold)
                    val durationMins = if (event.endTime != null) {
                        (event.endTime - event.startTime) / 60000
                    } else {
                        (System.currentTimeMillis() - event.startTime) / 60000
                    }
                    Text("${durationMins} min", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun PartnerDetailsSheet(
    partnerStatus: UserStatus?,
    myStatus: UserStatus?,
    partnerName: String,
    timeline: List<StayEvent>,
    onHistoryDaySelect: (Int) -> Unit,
    syncStatus: String = "idle",
    batchVersion: Int = 0
) {
    val formatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var selectedDay by remember { mutableStateOf(0) }
    
    LaunchedEffect(Unit) {
        onHistoryDaySelect(0)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        // Drag handle is already provided by BottomSheetScaffold
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = partnerName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (partnerStatus?.onlineStatus == "online") "Online agora" else "Offline",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (partnerStatus?.onlineStatus == "online") Color(0xFF4CAF50) else Color.Gray
                )
            }
            
            // Check-in Button (Simulated)
            Button(
                onClick = { /* TODO */ },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LovePink)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Check-in")
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Status Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Battery
            StatusItem(
                icon = if (partnerStatus?.isCharging == true) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull,
                label = "Bateria",
                value = "${partnerStatus?.batteryLevel ?: 0}%",
                iconColor = if ((partnerStatus?.batteryLevel ?: 0) < 20) Color.Red else Color(0xFF4CAF50)
            )
            
            // Last Seen
            StatusItem(
                icon = Icons.Default.AccessTime,
                label = "Visto por último",
                value = partnerStatus?.lastUpdated?.let { formatter.format(Date(it)) } ?: "--:--"
            )
            
            // Distance
            val distance = if (myStatus != null && partnerStatus != null) {
                LocationUtils.calculateDistance(myStatus.latitude, myStatus.longitude, partnerStatus.latitude, partnerStatus.longitude)
            } else null
            
            StatusItem(
                icon = Icons.Default.Route,
                label = "Distância",
                value = distance?.let { LocationUtils.formatDistance(it) } ?: "---"
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Place Status
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(partnerStatus?.currentPlaceEmoji ?: "📍", fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = partnerStatus?.currentPlaceName ?: "Em movimento",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val arrivalTime = partnerStatus?.locationArrivalTime
                    val timeAtLocation = if (arrivalTime != null) {
                        val diff = System.currentTimeMillis() - arrivalTime
                        val mins = diff / 60000
                        if (mins < 1) "Acabou de chegar"
                        else if (mins < 60) "Há $mins min"
                        else "Há ${mins / 60}h e ${mins % 60}min"
                    } else null

                    Text(
                        text = if (timeAtLocation != null) timeAtLocation else "Atualizado agora",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sync Status
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = when (syncStatus) {
                    "syncing" -> Color(0xFFFFF3E0)
                    "error" -> Color(0xFFFFEBEE)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when (syncStatus) {
                        "syncing" -> Icons.Default.Sync
                        "error" -> Icons.Default.Warning
                        else -> Icons.Default.Cloud
                    },
                    contentDescription = null,
                    tint = when (syncStatus) {
                        "error" -> Color(0xFFC62828)
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (syncStatus) {
                            "syncing" -> "Sincronizando..."
                            "error" -> "Erro na sincronização"
                            else -> "Sincronização ativa"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when (syncStatus) {
                            "error" -> Color(0xFFC62828)
                            else -> Color.Unspecified
                        }
                    )
                    if (batchVersion > 0) {
                        Text(
                            text = "Protocolo v$batchVersion",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray
                        )
                    }
                }
                if (partnerStatus?.lastUpdated != null) {
                    Text(
                        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(partnerStatus.lastUpdated)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Histórico de hoje",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Day Selector
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(21) { day ->
                FilterChip(
                    selected = selectedDay == day,
                    onClick = { 
                        selectedDay = day
                        onHistoryDaySelect(day)
                    },
                    label = { Text(if (day == 0) "Hoje" else "$day d atrás") }
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Timeline
        if (timeline.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                Text("Nenhum registro para este dia", color = Color.Gray)
            }
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(timeline) { event ->
                    TimelineItem(event, formatter)
                }
            }
        }
    }
}

@Composable
fun StatusItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    iconColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
    }
}

@Composable
fun OsmMapView(
    myStatus: UserStatus?,
    partnerStatus: UserStatus?,
    partnerPath: List<GeoPoint>,
    savedPlaces: List<PlaceEntity>,
    settings: SettingsEntity?,
    mapType: ITileSource,
    followMode: Int,
    showConnectionLine: Boolean,
    initialCenterDone: Boolean,
    mapView: MapView,
    partnerMarker: Marker,
    onFollowReset: () -> Unit,
    onInitialCenterDone: () -> Unit,
    onMarkerClick: (Int) -> Unit
) {
    val context = LocalContext.current
    
    // Configuração do User-Agent
    remember {
        Configuration.getInstance().load(
            context,
            androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
        )
        true
    }

    val mapView = remember { MapView(context) }
    
    val myLocationOverlay = remember {
        MyLocationNewOverlay(GpsMyLocationProvider(context), mapView).apply {
            enableMyLocation()
            setDrawAccuracyEnabled(true)
        }
    }
    
    val myMarker = remember { 
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
    }
    
    // Linha de fundo (sombra/borda) para contraste
    val connectionLineBackground = remember {
        Polyline(mapView).apply {
            outlinePaint.color = android.graphics.Color.WHITE
            outlinePaint.strokeWidth = 24f
            outlinePaint.strokeCap = Paint.Cap.ROUND
        }
    }
    
    val connectionLine = remember { 
        Polyline(mapView).apply {
            outlinePaint.color = android.graphics.Color.parseColor("#E91E63") // Pink vibrante
            outlinePaint.strokeWidth = 14f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(30f, 20f), 0f)
        }
    }
    val distanceMarker = remember {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            infoWindow = null // Desabilitar info window padrão
        }
    }
    val heartPolygon = remember { Polygon(mapView) }
    val breadcrumbsLine = remember {
        Polyline(mapView).apply {
            outlinePaint.color = android.graphics.Color.parseColor("#B8E0FF")
            outlinePaint.strokeWidth = 6f
            outlinePaint.alpha = 150
            // Optimization for many points
            isGeodesic = true
        }
    }

    AndroidView<MapView>(
        factory = {
            mapView.apply {
                setTileSource(mapType)
                setMultiTouchControls(true)
                zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(15.0)

                overlays.add(myLocationOverlay)
                overlays.add(breadcrumbsLine)
                overlays.add(connectionLineBackground)
                overlays.add(connectionLine)
                overlays.add(distanceMarker)
                overlays.add(myMarker)
                overlays.add(partnerMarker)
                overlays.add(heartPolygon)
            }
        },
        update = { mv ->
            mv.setTileSource(mapType)
            
            // Ajustar cor da linha de fundo dependendo do tipo de mapa para contraste
            connectionLineBackground.outlinePaint.color = if (mapType == TileSourceFactory.MAPNIK) {
                android.graphics.Color.WHITE
            } else {
                android.graphics.Color.BLACK
            }
            
            val myPoint = if (myStatus != null && (myStatus.latitude != 0.0 || myStatus.longitude != 0.0)) {
                GeoPoint(myStatus.latitude, myStatus.longitude)
            } else null

            val partnerPoint = if (partnerStatus != null && (partnerStatus.latitude != 0.0 || partnerStatus.longitude != 0.0)) {
                GeoPoint(partnerStatus.latitude, partnerStatus.longitude)
            } else null

            // Focar se solicitado
            when (followMode) {
                1 -> if (myPoint != null) {
                    mv.controller.animateTo(myPoint)
                    mv.controller.setZoom(17.0)
                    onFollowReset()
                }
                2 -> if (partnerPoint != null) {
                    mv.controller.animateTo(partnerPoint)
                    mv.controller.setZoom(17.0)
                    onFollowReset()
                }
            }

            // Atualiza Breadcrumbs
            if (partnerPath.isNotEmpty()) {
                breadcrumbsLine.setPoints(partnerPath)
                breadcrumbsLine.isEnabled = true
            } else {
                breadcrumbsLine.isEnabled = false
            }
            
            // Atualiza Lugares Salvos
            // Remover marcadores antigos de lugares
            mv.overlays.removeAll { it is Marker && it !in listOf(myMarker, partnerMarker, distanceMarker) }
            
            savedPlaces.forEach { place ->
                val m = Marker(mv).apply {
                    position = GeoPoint(place.latitude, place.longitude)
                    icon = MapUtils.getPlaceMarkerIcon(context, place.emoji)
                    title = place.name
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                mv.overlays.add(m)
            }

            // Atualiza Marcador Meu
            if (myPoint != null) {
                myMarker.position = myPoint
                myMarker.icon = MapUtils.getMarkerIcon(
                    context, 
                    settings?.myProfilePhotoPath, 
                    null, 
                    android.graphics.Color.parseColor("#FF85A1") // LovePink
                )
                myMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                myMarker.title = settings?.myName ?: "Eu"
                myMarker.isEnabled = true
                myMarker.setOnMarkerClickListener { _, _ ->
                    onMarkerClick(1)
                    true
                }
            } else {
                myMarker.isEnabled = false
            }

            // Atualiza Marcador do Parceiro
            if (partnerPoint != null) {
                val isStale = (System.currentTimeMillis() - (partnerStatus?.lastUpdated ?: 0)) > 30 * 60 * 1000
                partnerMarker.icon = MapUtils.getMarkerIcon(
                    context,
                    settings?.partnerProfilePhotoPath,
                    partnerStatus?.profilePhotoBase64,
                    android.graphics.Color.parseColor("#B8E0FF"), // LoveBlue
                    isStale
                )
                partnerMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                partnerMarker.title = settings?.partnerName ?: "Parceiro"
                partnerMarker.isEnabled = true
                partnerMarker.setOnMarkerClickListener { _, _ ->
                    onMarkerClick(2)
                    true
                }
            } else {
                partnerMarker.isEnabled = false
            }

            // Atualiza Linha de Conexão e Distância
            if (showConnectionLine && myPoint != null && partnerPoint != null) {
                connectionLineBackground.setPoints(listOf(myPoint, partnerPoint))
                connectionLineBackground.isEnabled = true
                
                connectionLine.setPoints(listOf(myPoint, partnerPoint))
                connectionLine.isEnabled = true
                
                val distance = LocationUtils.calculateDistance(myPoint.latitude, myPoint.longitude, partnerPoint.latitude, partnerPoint.longitude)
                val distanceKm = distance / 1000.0
                
                // Marcador de distância no ponto médio
                val midPoint = GeoPoint(
                    (myPoint.latitude + partnerPoint.latitude) / 2.0,
                    (myPoint.longitude + partnerPoint.longitude) / 2.0
                )
                distanceMarker.position = midPoint
                distanceMarker.icon = MapUtils.getDistanceLabelIcon(context, distanceKm)
                distanceMarker.isEnabled = true

                if (distance < 100.0) {
                    heartPolygon.points = Polygon.pointsAsCircle(midPoint, 30.0)
                    heartPolygon.fillPaint.color = android.graphics.Color.argb(60, 255, 133, 161) // LovePink transparente
                    heartPolygon.outlinePaint.color = android.graphics.Color.argb(180, 255, 133, 161)
                    heartPolygon.outlinePaint.strokeWidth = 3f
                    heartPolygon.isEnabled = true
                } else {
                    heartPolygon.isEnabled = false
                }
            } else {
                connectionLineBackground.isEnabled = false
                connectionLine.isEnabled = false
                distanceMarker.isEnabled = false
                heartPolygon.isEnabled = false
            }

            // Auto-centralizar e zoom para mostrar ambos na primeira vez
            if (!initialCenterDone) {
                if (myPoint != null && partnerPoint != null) {
                    val box = BoundingBox.fromGeoPoints(listOf(myPoint, partnerPoint))
                    // Usar post para garantir que o mapa já tem dimensões
                    mv.post {
                        mv.zoomToBoundingBox(box.increaseByScale(1.8f), true)
                        onInitialCenterDone()
                    }
                } else if (myPoint != null) {
                    mv.controller.setCenter(myPoint)
                    mv.controller.setZoom(15.0)
                    onInitialCenterDone()
                } else if (partnerPoint != null) {
                    mv.controller.setCenter(partnerPoint)
                    mv.controller.setZoom(15.0)
                    onInitialCenterDone()
                }
            }

            mv.invalidate()
        }
    )

    DisposableEffect(Unit) {
        onDispose {
            myLocationOverlay.disableMyLocation()
            mapView.onDetach()
        }
    }
}
