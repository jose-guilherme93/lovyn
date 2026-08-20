package com.example.lovyn.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date

enum class OnboardingStep {
    PERSONAL_INFO,
    TAILSCALE_SETUP
}

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        if (viewModel.tailscaleToken.isBlank()) {
            val isEmulator = android.os.Build.FINGERPRINT.contains("generic") ||
                             android.os.Build.PRODUCT.contains("sdk") ||
                             android.os.Build.MODEL.contains("Emulator") ||
                             android.os.Build.HARDWARE.contains("goldfish")
            if (isEmulator) {
                viewModel.tailscaleToken = "tskey-auth-k4MnAS29gz11CNTRL-MVfbneMxmCiki2desbDNCiDgAkwHQgCwh"
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(modifier = Modifier.height(48.dp))
            
            StepIndicator(currentStep = viewModel.currentStep)
            
            Spacer(modifier = Modifier.height(32.dp))

            AnimatedContent(
                targetState = viewModel.currentStep,
                transitionSpec = {
                    if (targetState > initialState) {
                        slideInHorizontally { it } + fadeIn() togetherWith
                                slideOutHorizontally { -it } + fadeOut()
                    } else {
                        slideInHorizontally { -it } + fadeIn() togetherWith
                                slideOutHorizontally { it } + fadeOut()
                    }
                },
                label = "onboarding_step"
            ) { step ->
                when (step) {
                    OnboardingStep.PERSONAL_INFO -> {
                        PersonalInfoStep(
                            name = viewModel.name,
                            onNameChange = { viewModel.name = it },
                            surname = viewModel.surname,
                            onSurnameChange = { viewModel.surname = it },
                            email = viewModel.email,
                            onEmailChange = { viewModel.email = it },
                            birthDate = viewModel.birthDate,
                            onBirthDateChange = { viewModel.birthDate = it },
                            onNext = { viewModel.currentStep = OnboardingStep.TAILSCALE_SETUP }
                        )
                    }
                    OnboardingStep.TAILSCALE_SETUP -> {
                        TailscaleSetupStep(
                            token = viewModel.tailscaleToken,
                            onTokenChange = { viewModel.tailscaleToken = it },
                            onBack = { viewModel.currentStep = OnboardingStep.PERSONAL_INFO },
                            onFinish = { viewModel.complete(onComplete) },
                            onOpenConsole = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://login.tailscale.com/admin/settings/keys"))
                                context.startActivity(intent)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StepIndicator(currentStep: OnboardingStep) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        StepDot(active = true)
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.width(40.dp).height(2.dp).background(
            if (currentStep == OnboardingStep.TAILSCALE_SETUP) MaterialTheme.colorScheme.primary 
            else MaterialTheme.colorScheme.outlineVariant
        ))
        Spacer(modifier = Modifier.width(8.dp))
        StepDot(active = currentStep == OnboardingStep.TAILSCALE_SETUP)
    }
}

@Composable
fun StepDot(active: Boolean) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalInfoStep(
    name: String, onNameChange: (String) -> Unit,
    surname: String, onSurnameChange: (String) -> Unit,
    email: String, onEmailChange: (String) -> Unit,
    birthDate: Long, onBirthDateChange: (Long) -> Unit,
    onNext: () -> Unit
) {
    val datePickerState = rememberDatePickerState()
    var showDatePicker by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Bem-vindo ao Lovyn",
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = "Para começar, precisamos de algumas informações básicas para personalizar sua experiência.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
        
        Spacer(modifier = Modifier.height(40.dp))
        
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Nome") },
            leadingIcon = { Icon(Icons.Default.Person, null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        OutlinedTextField(
            value = surname,
            onValueChange = onSurnameChange,
            label = { Text("Sobrenome") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            label = { Text("Email") },
            leadingIcon = { Icon(Icons.Default.Email, null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        OutlinedCard(
            onClick = { showDatePicker = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Cake, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (birthDate == 0L) "Data de Nascimento" 
                           else DateFormat.getDateInstance().format(Date(birthDate)),
                    color = if (birthDate == 0L) MaterialTheme.colorScheme.onSurfaceVariant 
                            else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        
        if (showDatePicker) {
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        onBirthDateChange(datePickerState.selectedDateMillis ?: 0L)
                        showDatePicker = false
                    }) {
                        Text("Confirmar")
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }
        
        Spacer(modifier = Modifier.height(48.dp))
        
        Button(
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            enabled = name.isNotBlank() && surname.isNotBlank() && email.isNotBlank() && birthDate != 0L
        ) {
            Text("Próximo Passo", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Default.ArrowForward, null)
        }
    }
}

@Composable
fun TailscaleSetupStep(
    token: String,
    onTokenChange: (String) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onOpenConsole: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Conexão Obrigatória",
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = "O Lovyn exige a tecnologia da Tailscale para criar um túnel seguro entre você e seu parceiro. Sem isso, o app não funcionará fora de casa.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                InstructionItem(number = "1", text = "Toque no botão abaixo para ir ao console do Tailscale.")
                Spacer(modifier = Modifier.height(12.dp))
                InstructionItem(number = "2", text = "Gere uma 'Auth Key'. Marque 'Reusable' e 'Ephemeral' para melhor experiência.")
                Spacer(modifier = Modifier.height(12.dp))
                InstructionItem(number = "3", text = "Copie a chave e cole-a no campo abaixo.")
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = onOpenConsole,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
        ) {
            Icon(Icons.Default.Key, null)
            Spacer(modifier = Modifier.width(12.dp))
            Text("Gerar Chave no Tailscale", fontWeight = FontWeight.Bold)
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        OutlinedTextField(
            value = token,
            onValueChange = onTokenChange,
            label = { Text("Auth Key (Obrigatório)") },
            placeholder = { Text("tskey-auth-...") },
            leadingIcon = { Icon(Icons.Default.VpnKey, null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            isError = token.isNotBlank() && !token.startsWith("tskey-auth-") && !token.startsWith("tskey-k-")
        )
        
        if (token.isNotBlank() && !token.startsWith("tskey-auth-") && !token.startsWith("tskey-k-")) {
            Text(
                "A chave deve começar com 'tskey-auth-' ou 'tskey-k-'",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(48.dp))
        
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Voltar")
            }
            Spacer(modifier = Modifier.width(16.dp))
            Button(
                onClick = onFinish,
                modifier = Modifier.weight(1.5f).height(56.dp),
                shape = RoundedCornerShape(16.dp),
                enabled = token.startsWith("tskey-auth-") || token.startsWith("tskey-k-")
            ) {
                Text("Concluir", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun InstructionItem(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondary),
            contentAlignment = Alignment.Center
        ) {
            Text(number, color = MaterialTheme.colorScheme.onSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}
