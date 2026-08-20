package com.example.lovyn.ui.screens

import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.sync.VpnConnectionStatus
import com.example.lovyn.util.PairingLinkBuilder
import com.example.lovyn.util.QrCodeGenerator
import com.example.lovyn.util.QrCodeScanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToConnection: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToAdvanced: () -> Unit
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    var clickCount by remember { mutableStateOf(0) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { 
                    Text(
                        "Ajustes", 
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.clickable {
                            clickCount++
                            if (clickCount >= 5) {
                                viewModel.toggleBdsmMode()
                                clickCount = 0
                                Toast.makeText(context, if (viewModel.isBdsmModeEnabled) "Modo BDSM Ativado \uD83D\uDDA4" else "Modo BDSM Desativado", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Perfil Card
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onNavigateToProfile() },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(viewModel.myName.ifBlank { "Seu Nome" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Ver perfil", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.outline)
                }
            }

            SettingsMenuTarget("Conexão", "Pareamento e VPN", Icons.Default.Link, onNavigateToConnection)
            SettingsMenuTarget("Privacidade", "Notificações e leitura", Icons.Default.Notifications, onNavigateToPrivacy)
            SettingsMenuTarget("História", "Nossas datas", Icons.Default.Favorite, onNavigateToHistory)
            SettingsMenuTarget("Avançado", "Logs e sistema", Icons.Default.Settings, onNavigateToAdvanced)

            Spacer(Modifier.height(24.dp))
            
            Text(
                "Lovyn v1.2.0",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
fun SettingsMenuTarget(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val vpnState by viewModel.vpnState.collectAsState()
    
    var showQrDialog by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var scannedPairingInfo by remember { mutableStateOf<PairingLinkBuilder.PairingInfo?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) showScanner = true
        else Toast.makeText(context, "Permissão de câmera necessária", Toast.LENGTH_SHORT).show()
    }

    if (showQrDialog) {
        Dialog(onDismissRequest = { showQrDialog = false }) {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Seu QR Code", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    val link = viewModel.generatePairingLink(context)
                    val qrBitmap = remember(link) { QrCodeGenerator.generateQrCode(link, 512) }
                    if (qrBitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(200.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { showQrDialog = false }) { Text("Fechar") }
                }
            }
        }
    }

    if (showScanner) {
        Dialog(onDismissRequest = { showScanner = false }) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                QrCodeScanner(
                    onScan = { uriString ->
                        val info = PairingLinkBuilder.parseUri(uriString)
                        if (info != null) {
                            scannedPairingInfo = info
                            showScanner = false
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(onClick = { showScanner = false }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                    Icon(Icons.Default.Close, null, tint = Color.White)
                }
            }
        }
    }

    if (scannedPairingInfo != null) {
        PairingLinkHandler(
            pairingInfo = scannedPairingInfo!!,
            onConfirm = {
                viewModel.partnerIpInput = scannedPairingInfo!!.addr
                viewModel.pairingCodeInput = scannedPairingInfo!!.code
                viewModel.pairManual(scannedPairingInfo!!.fingerprint)
            },
            onSuccess = { scannedPairingInfo = null },
            onDismiss = { scannedPairingInfo = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Conexão") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VpnLock, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Tailscale (VPN)", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Switch(
                            checked = vpnState.status == VpnConnectionStatus.CONNECTED || vpnState.status == VpnConnectionStatus.CONNECTING,
                            onCheckedChange = { viewModel.toggleVpn() }
                        )
                    }
                    
                    if (vpnState.status == VpnConnectionStatus.CONNECTED) {
                        Text("Status: Conectado", color = Color(0xFF2E7D32), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                        Text("Hostname: ${viewModel.tailscaleHostname}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    } else if (vpnState.status == VpnConnectionStatus.CONNECTING) {
                        Text("Status: Conectando...", color = Color.Gray, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                    }

                    Spacer(Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = viewModel.tailscaleAuthKey,
                        onValueChange = { 
                            viewModel.tailscaleAuthKey = it
                            viewModel.save()
                        },
                        label = { Text("Auth Key do Tailscale") },
                        placeholder = { Text("tskey-auth-...") },
                        leadingIcon = { Icon(Icons.Default.VpnKey, null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                    )
                    
            TextButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://login.tailscale.com/admin/settings/keys"))
                            context.startActivity(intent)
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Obter nova chave", fontSize = 12.sp)
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = viewModel.tailscaleHostname,
                        onValueChange = {
                            viewModel.tailscaleHostname = com.example.lovyn.util.HostnameSanitizer.sanitizeSimple(it)
                            viewModel.save()
                        },
                        label = { Text("Hostname na rede Tailscale") },
                        leadingIcon = { Icon(Icons.Default.Computer, null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        supportingText = {
                            Text("Máx. 63 caracteres: a-z, 0-9, hífens")
                        }
                    )
                }
            }

            Column {
                Text("Pareamento", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!viewModel.isPaired) {
                            OutlinedTextField(
                                value = viewModel.pairingCodeInput,
                                onValueChange = { viewModel.onPairingCodeInputChanged(it) },
                                label = { Text("Código do Parceiro") },
                                placeholder = { Text("LOV-XXX-XXX") },
                                leadingIcon = { Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.primary) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            if (viewModel.isConnecting) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.height(8.dp))
                                    Text(viewModel.statusMessage, style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Button(
                                onClick = { viewModel.pairManual() },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = viewModel.pairingCodeInput.length >= 11 && !viewModel.isConnecting
                            ) {
                                Text("Vincular ao Parceiro")
                            }

                            OutlinedButton(
                                onClick = {
                                    if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) showScanner = true
                                    else permissionLauncher.launch(android.Manifest.permission.CAMERA)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.QrCodeScanner, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Escanear QR")
                            }
                            
                            HorizontalDivider()
                            
                            if (viewModel.pairingCode.isEmpty()) {
                                TextButton(onClick = { viewModel.generatePairingCode() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Gerar meu código")
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    Text("Seu Código:", style = MaterialTheme.typography.labelSmall)
                                    Text(viewModel.pairingCode, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = MaterialTheme.colorScheme.primary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { showQrDialog = true }) { Text("Ver QR") }
                                        TextButton(onClick = {
                                            val link = viewModel.generatePairingLink(context)
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "Conecte-se comigo no Lovyn: $link")
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Compartilhar Link"))
                                        }) { Text("Compartilhar") }
                                    }
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Parceiro", style = MaterialTheme.typography.labelSmall)
                                    Text(viewModel.partnerName, fontWeight = FontWeight.Bold)
                                    Text(viewModel.partnerAddress, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                }
                                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF2E7D32))
                            }
                            
                            Spacer(Modifier.height(16.dp))
                            
                            TextButton(
                                onClick = { viewModel.isPaired = false; viewModel.save() },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Desvincular Parceiro")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Privacidade") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } })
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Confirmações de Leitura", fontWeight = FontWeight.Bold)
                            Text("Seu parceiro saberá quando você ler mensagens.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                        Switch(checked = viewModel.readReceiptsEnabled, onCheckedChange = { 
                            viewModel.readReceiptsEnabled = it
                            viewModel.save()
                        })
                    }
                }
            }

            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notificação Persistente", fontWeight = FontWeight.Bold)
                            Text("Mantém o app ativo em background.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                        Switch(checked = viewModel.showPersistentNotification, onCheckedChange = { 
                            viewModel.showPersistentNotification = it
                            viewModel.save()
                        })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Nossa História") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } })
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingsTextField(viewModel.meetingDate, { viewModel.meetingDate = it; viewModel.save() }, "Quando nos conhecemos?", Icons.Default.Favorite)
            SettingsTextField(viewModel.anniversaryDate, { viewModel.anniversaryDate = it; viewModel.save() }, "Início do namoro", Icons.Default.Celebration)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    backupViewModel: BackupViewModel = viewModel(),
    onNavigateToLogs: () -> Unit,
    onNavigateToStorage: () -> Unit,
    onNavigateToBdsm: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Avançado") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } })
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sincronização", fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { viewModel.triggerFullSync() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Sync, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Forçar Sincronização Total")
                    }
                    OutlinedButton(onClick = onNavigateToLogs, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Description, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Ver Logs do Sistema")
                    }
                }
            }

            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Localização (GPS)", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TrackingModeOption("Economia", "Menos GPS", "MAXIMUM_BATTERY", viewModel.trackingMode) { viewModel.trackingMode = it; viewModel.save() }
                        TrackingModeOption("Equilibrado", "Padrão", "BALANCED", viewModel.trackingMode) { viewModel.trackingMode = it; viewModel.save() }
                        TrackingModeOption("Precisão", "Tempo Real", "MAXIMUM_ACCURACY", viewModel.trackingMode) { viewModel.trackingMode = it; viewModel.save() }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onNavigateToStorage, modifier = Modifier.weight(1f)) { Text("Mídia", fontSize = 12.sp) }
                if (viewModel.isBdsmModeEnabled) {
                    Button(onClick = onNavigateToBdsm, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color.Black)) { 
                        Text("BDSM", color = Color.White, fontSize = 12.sp) 
                    }
                }
            }
        }
    }
}

@Composable
fun TrackingModeOption(title: String, subtitle: String, mode: String, currentMode: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onSelect(mode) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = currentMode == mode, onClick = { onSelect(mode) })
        Text(title, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun SettingsTextField(value: String, onValueChange: (String) -> Unit, label: String, icon: ImageVector) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    )
}
