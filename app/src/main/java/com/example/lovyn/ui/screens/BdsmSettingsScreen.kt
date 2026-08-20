package com.example.lovyn.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BdsmSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    calendarViewModel: CalendarViewModel = viewModel(),
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()
    val roles = listOf("NONE", "DOM", "SUB", "SWITCH")
    
    val suggestedTasks = listOf(
        "Relatório Diário de Obediência",
        "Beber 2L de Água (enviar foto)",
        "Escrever 'Eu pertenço a você' 10x",
        "Punição: Sem doces por 24h",
        "Tarefa: Organizar o quarto para o Dom",
        "Momento de meditação de submissão"
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Dinâmica D/s", fontWeight = FontWeight.ExtraBold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Black
                )
            )
        },
        containerColor = Color.Black
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Text(
                "Espaço reservado para a dinâmica de poder do casal. Use com respeito e consentimento.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
                lineHeight = 18.sp
            )

            // Enhanced Role Selection
            Column {
                Text(
                    "Seu Papel", 
                    color = Color.White, 
                    fontWeight = FontWeight.Bold, 
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    roles.forEach { role ->
                        val isSelected = viewModel.bdsmRole == role
                        val roleColor = when(role) {
                            "DOM" -> Color.Red
                            "SUB" -> Color(0xFF9C27B0) // Purple
                            "SWITCH" -> Color(0xFF2196F3) // Blue
                            else -> Color(0xFF333333)
                        }
                        
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) roleColor else Color(0xFF1A1A1A))
                                .clickable { 
                                    viewModel.bdsmRole = role
                                    viewModel.save()
                                }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = when(role) {
                                        "DOM" -> Icons.Default.Gavel
                                        "SUB" -> Icons.Default.Lock
                                        "SWITCH" -> Icons.Default.SwapHoriz
                                        else -> Icons.Default.Person
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else Color.Gray,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = role,
                                    color = if (isSelected) Color.White else Color.Gray,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Suggested Tasks Section
            Column {
                Text(
                    "Sugestões de Tarefas", 
                    color = Color.White, 
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                suggestedTasks.forEach { taskTitle ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                        shape = RoundedCornerShape(20.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF333333))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Assignment, null, tint = Color.Red, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(taskTitle, color = Color.White, modifier = Modifier.weight(1f), fontSize = 14.sp)
                            IconButton(onClick = {
                                val cal = java.util.Calendar.getInstance()
                                val assigned = if (viewModel.bdsmRole == "DOM") viewModel.partnerName else viewModel.myName
                                calendarViewModel.addTask(
                                    title = "[D/s] $taskTitle",
                                    description = "Tarefa gerada via menu BDSM.",
                                    date = cal,
                                    assignedTo = assigned
                                )
                            }) {
                                Icon(Icons.Default.AddCircle, contentDescription = null, tint = Color.Red)
                            }
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.1f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    "Lembre-se: SSC (Safe, Sane, Consensual) sempre em primeiro lugar. O consentimento é a base de toda dinâmica saudável.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Red.copy(alpha = 0.8f),
                    modifier = Modifier.padding(16.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
