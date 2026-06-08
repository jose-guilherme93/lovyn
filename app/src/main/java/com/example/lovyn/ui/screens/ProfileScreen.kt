package com.example.lovyn.ui.screens

import android.app.Application
import android.net.Uri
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.SettingsEntity
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.io.File

class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsDao = DatabaseProvider.getDatabase(application).settingsDao()
    
    var name by mutableStateOf("")
    var phrase by mutableStateOf("")
    var mood by mutableStateOf("😊")
    var profilePhotoPath by mutableStateOf<String?>(null)
    
    var showSavedMessage by mutableStateOf(false)

    init {
        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull() ?: SettingsEntity()
            name = settings.myName
            phrase = settings.myPhrase
            mood = settings.myMood.ifBlank { "😊" }
            profilePhotoPath = settings.myProfilePhotoPath
        }
    }

    fun save(context: android.content.Context) {
        viewModelScope.launch {
            val current = settingsDao.getSettings().firstOrNull() ?: SettingsEntity()
            settingsDao.updateSettings(
                current.copy(
                    myName = name,
                    myPhrase = phrase,
                    myMood = mood,
                    myProfilePhotoPath = profilePhotoPath
                )
            )
            showSavedMessage = true
        }
    }

    fun updatePhoto(context: android.content.Context, uri: Uri) {
        viewModelScope.launch {
            val file = File(context.filesDir, "my_profile.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            profilePhotoPath = file.absolutePath
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = viewModel(),
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.updatePhoto(context, it) }
    }

    val predefinedMoods = listOf("😊", "😢", "🔥", "🤔", "😴", "🥳", "😇", "🤡")

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Meu Perfil", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (viewModel.showSavedMessage) {
                        Icon(Icons.Default.Check, contentDescription = "Salvo", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 16.dp))
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(2000)
                            viewModel.showSavedMessage = false
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { photoLauncher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (viewModel.profilePhotoPath != null) {
                    AsyncImage(
                        model = File(viewModel.profilePhotoPath!!),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Default.AddAPhoto, contentDescription = null, size = 40.dp)
                }
            }
            
            Text(
                "Toque para mudar a foto",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = viewModel.name,
                onValueChange = { viewModel.name = it },
                label = { Text("Seu Nome") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = viewModel.phrase,
                onValueChange = { viewModel.phrase = it },
                label = { Text("Frase do Dia") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("Ex: Te amo hoje mais que ontem") }
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                "Como você está se sentindo?",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Start).padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                predefinedMoods.forEach { m ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (viewModel.mood == m) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { viewModel.mood = m },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(m, fontSize = 24.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = viewModel.mood,
                onValueChange = { viewModel.mood = it },
                label = { Text("Status Personalizado") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                leadingIcon = { Icon(Icons.Default.SentimentSatisfied, null) }
            )

            Spacer(modifier = Modifier.height(40.dp))

            Button(
                onClick = { viewModel.save(context) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Salvar Perfil", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun Icon(icon: androidx.compose.ui.graphics.vector.ImageVector, contentDescription: String?, size: androidx.compose.ui.unit.Dp) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = Modifier.size(size)
    )
}
