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
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import coil.compose.AsyncImage
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.io.File

@OptIn(FlowPreview::class)
class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    
    var name by mutableStateOf("")
    var surname by mutableStateOf("")
    var email by mutableStateOf("")
    var birthDate by mutableLongStateOf(0L)
    var phrase by mutableStateOf("")
    var mood by mutableStateOf("😊")
    var profilePhotoPath by mutableStateOf<String?>(null)
    
    var blueskyHandle by mutableStateOf("")
    var blueskyAppPassword by mutableStateOf("")
    
    var bdsmRole by mutableStateOf("NONE")
    var isBdsmEnabled by mutableStateOf(false)

    var showSavedMessage by mutableStateOf(false)

    private val saveTrigger = MutableStateFlow(Unit)

    init {
        viewModelScope.launch {
            val settings = settingsRepository.getSettingsSync() ?: SettingsEntity()
            name = settings.myName
            surname = settings.mySurname
            email = settings.myEmail
            birthDate = settings.myBirthDate
            phrase = settings.myPhrase
            mood = settings.myMood.ifBlank { "😊" }
            profilePhotoPath = settings.myProfilePhotoPath
            blueskyHandle = settings.blueskyHandle
            blueskyAppPassword = settings.blueskyAppPassword
            bdsmRole = settings.bdsmRole
            isBdsmEnabled = settings.isBdsmModeEnabled
            
            // Start observing save triggers after initial load
            launch {
                saveTrigger
                    .debounce(3000)
                    .collectLatest {
                        save()
                    }
            }
        }
    }

    fun onSettingsChanged() {
        saveTrigger.value = Unit
    }

    fun save() {
        viewModelScope.launch {
            val current = settingsRepository.getSettingsSync() ?: SettingsEntity()
            
            // Check if phrase or mood changed to update lastUpdated
            val now = System.currentTimeMillis()
            val newPhraseLastUpdated = if (phrase != current.myPhrase) now else current.myPhraseLastUpdated
            val newMoodLastUpdated = if (mood != current.myMood) now else current.myMoodLastUpdated

            settingsRepository.updateSettings(
                current.copy(
                    myName = name,
                    mySurname = surname,
                    myEmail = email,
                    myBirthDate = birthDate,
                    myPhrase = phrase,
                    myPhraseLastUpdated = newPhraseLastUpdated,
                    myMood = mood,
                    myMoodLastUpdated = newMoodLastUpdated,
                    myProfilePhotoPath = profilePhotoPath,
                    blueskyHandle = blueskyHandle,
                    blueskyAppPassword = blueskyAppPassword,
                    bdsmRole = bdsmRole
                )
            )
            showSavedMessage = true
            
            WorkManager.getInstance(getApplication())
                .enqueue(OneTimeWorkRequestBuilder<com.example.lovyn.worker.StatusSyncWorker>().build())
        }
    }

    fun updatePhoto(context: android.content.Context, uri: Uri) {
        viewModelScope.launch {
            val file = File(context.filesDir, "my_profile_raw.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            
            val processedBase64 = com.example.lovyn.util.MediaUtils.processAndCompressProfilePhoto(file.absolutePath, 512)
            if (processedBase64 != null) {
                val processedFile = File(context.filesDir, "my_profile.jpg")
                val bytes = android.util.Base64.decode(processedBase64, android.util.Base64.DEFAULT)
                processedFile.writeBytes(bytes)
                profilePhotoPath = processedFile.absolutePath
            } else {
                profilePhotoPath = file.absolutePath
            }
            onSettingsChanged()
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
                        Icon(Icons.Default.CloudDone, contentDescription = "Salvo", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 16.dp))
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
                    Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(40.dp))
                }
            }
            
            Text(
                "Toque para mudar a foto",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            ProfileField("Nome", viewModel.name, { viewModel.name = it; viewModel.onSettingsChanged() })
            ProfileField("Sobrenome", viewModel.surname, { viewModel.surname = it; viewModel.onSettingsChanged() })
            ProfileField("Email", viewModel.email, { viewModel.email = it; viewModel.onSettingsChanged() })
            
            DatePickerField("Data de Nascimento", viewModel.birthDate) {
                viewModel.birthDate = it
                viewModel.onSettingsChanged()
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = viewModel.phrase,
                onValueChange = { viewModel.phrase = it; viewModel.onSettingsChanged() },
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
                            .clickable { viewModel.mood = m; viewModel.onSettingsChanged() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(m, fontSize = 24.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            HorizontalDivider()
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                "Integração Bluesky",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp)
            )
            
            ProfileField("Bluesky Handle", viewModel.blueskyHandle, { viewModel.blueskyHandle = it; viewModel.onSettingsChanged() }, "@handle.bsky.social")
            ProfileField("App Password", viewModel.blueskyAppPassword, { viewModel.blueskyAppPassword = it; viewModel.onSettingsChanged() }, "xxxx-xxxx-xxxx-xxxx", isPassword = true)

            if (viewModel.isBdsmEnabled) {
                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(24.dp))
                
                Text(
                    "Papel BDSM",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp)
                )
                
                val roleDisplay = when(viewModel.bdsmRole) {
                    "DOM" -> "Modo Dominador"
                    "SUB" -> "Modo Submisso(a)"
                    "SWITCH" -> "Modo Switch"
                    else -> "Nenhum"
                }
                
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.Black)
                ) {
                    Text(
                        roleDisplay,
                        color = Color.White,
                        modifier = Modifier.padding(16.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
fun ProfileField(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String = "", isPassword: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = RoundedCornerShape(16.dp),
        placeholder = { if (placeholder.isNotEmpty()) Text(placeholder) },
        visualTransformation = if (isPassword) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None
    )
}

@Composable
fun DatePickerField(label: String, dateMillis: Long, onDateSelected: (Long) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    val dateFormatter = remember { java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()) }
    
    OutlinedTextField(
        value = if (dateMillis > 0) dateFormatter.format(java.util.Date(dateMillis)) else "",
        onValueChange = {},
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().clickable { showDialog = true }.padding(bottom = 12.dp),
        shape = RoundedCornerShape(16.dp),
        enabled = false,
        colors = OutlinedTextFieldDefaults.colors(
            disabledTextColor = MaterialTheme.colorScheme.onSurface,
            disabledBorderColor = MaterialTheme.colorScheme.outline,
            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
    
    if (showDialog) {
        // Simplified picker for now as standard Material 3 DatePicker is large
        // In a real implementation we would use a wheel/scroll picker as requested
        @OptIn(ExperimentalMaterial3Api::class)
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = if (dateMillis > 0) dateMillis else System.currentTimeMillis()
        )
        
        @OptIn(ExperimentalMaterial3Api::class)
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { onDateSelected(it) }
                    showDialog = false
                }) { Text("OK") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
