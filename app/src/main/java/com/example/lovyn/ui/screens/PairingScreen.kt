package com.example.lovyn.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.util.QrCodeGenerator
import com.example.lovyn.util.QrCodeScanner
import com.example.lovyn.data.repository.RepositoryProvider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairingScreen(
    onPair: (String, String, String?) -> Unit,
    onContinueLimited: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val vpnState by viewModel.vpnState.collectAsState()
    var showQrDialog by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var scannedPairingInfo by remember { mutableStateOf<com.example.lovyn.util.PairingLinkBuilder.PairingInfo?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) showScanner = true
        else Toast.makeText(context, "Permissão de câmera necessária", Toast.LENGTH_LONG).show()
    }

    if (scannedPairingInfo != null) {
        PairingLinkHandler(
            pairingInfo = scannedPairingInfo!!,
            onConfirm = {
                onPair(scannedPairingInfo!!.code, scannedPairingInfo!!.addr, scannedPairingInfo!!.fingerprint)
            },
            onSuccess = {
                scannedPairingInfo = null
                onContinueLimited()
            },
            onDismiss = { scannedPairingInfo = null }
        )
    }

    if (showQrDialog) {
        Dialog(onDismissRequest = { showQrDialog = false }) {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Seu QR Code", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    val link = viewModel.generatePairingLink(context)
                    val qrBitmap = remember(link) { QrCodeGenerator.generateQrCode(link, 512) }
                    if (qrBitmap != null) {
                        Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(200.dp))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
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
                        val info = com.example.lovyn.util.PairingLinkBuilder.parseUri(uriString)
                        if (info != null) {
                            scannedPairingInfo = info
                            showScanner = false
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(onClick = { showScanner = false }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vincular Parceiro", fontWeight = FontWeight.Black) },
                actions = {
                    IconButton(onClick = onNavigateToSettings) { Icon(Icons.Default.Settings, null) }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Profile Identity Card
            val appCtx = context.applicationContext
            val profileState = remember { RepositoryProvider.getUserProfileRepository(appCtx).getProfile() }
            val profile by profileState.collectAsState()

            profile?.let { p ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Você", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text(p.displayName.ifBlank { viewModel.myName }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            if (p.deviceHostname.isNotBlank()) {
                                Text(p.deviceHostname, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // Status Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTED) 
                        Color(0xFFE8F5E9) else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTED) 
                            Icons.Default.CheckCircle else Icons.Default.VpnLock, 
                        null,
                        tint = if (vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTED) Color(0xFF2E7D32) else Color.Gray
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rede Segura (Tailscale)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        Text(
                            when(vpnState.status) {
                                com.example.lovyn.sync.VpnConnectionStatus.CONNECTED -> "Conectado e seguro"
                                com.example.lovyn.sync.VpnConnectionStatus.CONNECTING -> "Estabelecendo conexão..."
                                else -> "Desconectado"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (vpnState.status != com.example.lovyn.sync.VpnConnectionStatus.CONNECTED && vpnState.status != com.example.lovyn.sync.VpnConnectionStatus.CONNECTING) {
                        TextButton(onClick = { viewModel.toggleVpn() }) { Text("Conectar") }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text("Seu Código", style = MaterialTheme.typography.labelSmall)
            Text(viewModel.pairingCode, fontSize = 42.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showQrDialog = true }) { 
                    Icon(Icons.Default.QrCode, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ver QR") 
                }
                TextButton(onClick = {
                    val link = viewModel.generatePairingLink(context)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Conecte-se comigo no Lovyn: $link")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Compartilhar"))
                }) { 
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Compartilhar") 
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(48.dp))

            Text("Código do Parceiro", fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = viewModel.pairingCodeInput,
                onValueChange = { viewModel.onPairingCodeInputChanged(it) },
                placeholder = { Text("LOV-XXX-XXX") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            )

            if (viewModel.isConnecting) {
                Spacer(Modifier.height(24.dp))
                CircularProgressIndicator()
                Spacer(Modifier.height(8.dp))
                Text(viewModel.statusMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { viewModel.pairManual() },
                enabled = viewModel.pairingCodeInput.length >= 11 && !viewModel.isConnecting && vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTED,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Vincular Agora", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) showScanner = true
                    else permissionLauncher.launch(android.Manifest.permission.CAMERA)
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.QrCodeScanner, null)
                Spacer(Modifier.width(8.dp))
                Text("Escanear QR Code", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(32.dp))
            TextButton(onClick = onContinueLimited) { Text("Pular por enquanto", color = Color.Gray) }
        }
    }
}
