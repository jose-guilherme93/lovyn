package com.example.lovyn.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.data.local.entity.StoryFactEntity
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.data.repository.StoryRepository
import com.example.lovyn.ui.theme.LovePink
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class StoryViewModel(application: android.app.Application) : androidx.lifecycle.AndroidViewModel(application) {
    private val repository = RepositoryProvider.getStoryRepository(application)
    val facts: StateFlow<List<StoryFactEntity>> = repository.getAllFacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addFact(title: String, description: String, date: Long) {
        viewModelScope.launch {
            repository.addFact(title, description, date)
        }
    }

    fun deleteFact(fact: StoryFactEntity) {
        viewModelScope.launch {
            repository.deleteFact(fact)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryScreen(
    onBack: () -> Unit,
    viewModel: StoryViewModel = viewModel()
) {
    val facts by viewModel.facts.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Nossa História", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = LovePink,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar Fato")
            }
        }
    ) { padding ->
        if (facts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Nossa história começa aqui... ❤️", color = Color.Gray)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                // The "Winding Thread" Canvas
                facts.let {
                    StoryTimelineThread(facts.size)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(48.dp)
                ) {
                    itemsIndexed(facts) { index, fact ->
                        StoryFactItem(
                            fact = fact,
                            index = index,
                            dateFormatter = dateFormatter,
                            onDelete = { viewModel.deleteFact(fact) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddStoryFactDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, desc, date ->
                viewModel.addFact(title, desc, date)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun StoryTimelineThread(itemCount: Int) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val path = Path()
        val startY = 100.dp.toPx()
        val spacing = 110.dp.toPx() // Roughly matches spacedBy + item height
        
        path.moveTo(size.width / 2, 0f)
        path.lineTo(size.width / 2, startY)
        
        for (i in 0 until itemCount) {
            val y = startY + (i * spacing)
            val isEven = i % 2 == 0
            val controlX = if (isEven) size.width * 0.2f else size.width * 0.8f
            
            path.quadraticBezierTo(
                controlX, y + spacing / 2,
                size.width / 2, y + spacing
            )
        }
        
        path.lineTo(size.width / 2, size.height)
        
        drawPath(
            path = path,
            color = LovePink.copy(alpha = 0.3f),
            style = Stroke(width = 4.dp.toPx())
        )
    }
}

@Composable
fun StoryFactItem(
    fact: StoryFactEntity,
    index: Int,
    dateFormatter: SimpleDateFormat,
    onDelete: () -> Unit
) {
    val isEven = index % 2 == 0
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isEven) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isEven) Spacer(modifier = Modifier.weight(0.2f))

        Card(
            modifier = Modifier.weight(0.8f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = dateFormatter.format(Date(fact.date)),
                    style = MaterialTheme.typography.labelSmall,
                    color = LovePink,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = fact.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
                if (fact.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = fact.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.DarkGray
                    )
                }
            }
        }

        if (isEven) Spacer(modifier = Modifier.weight(0.2f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStoryFactDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Momento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("O que aconteceu?") },
                    placeholder = { Text("Ex: Nossa primeira viagem") }
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Detalhes (opcional)") }
                )
                
                OutlinedTextField(
                    value = dateFormatter.format(Date(dateMillis)),
                    onValueChange = {},
                    label = { Text("Quando?") },
                    modifier = Modifier.clickable { showDatePicker = true },
                    enabled = false,
                    trailingIcon = { Icon(Icons.Default.Event, null) },
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, description, dateMillis) },
                enabled = title.isNotBlank()
            ) { Text("Adicionar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) { Text("OK") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
