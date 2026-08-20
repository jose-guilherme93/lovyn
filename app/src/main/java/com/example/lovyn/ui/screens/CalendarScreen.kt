package com.example.lovyn.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.model.CalendarTask
import com.example.lovyn.ui.theme.LoveBlue
import com.example.lovyn.ui.theme.LovePeach
import com.example.lovyn.ui.theme.LovePink
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel = viewModel(),
    onBack: () -> Unit = {}
) {
    val tasks by viewModel.tasks.collectAsState()
    val myName by viewModel.myName.collectAsState()
    val partnerName by viewModel.partnerName.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<CalendarTask?>(null) }
    var currentMonth by remember { mutableStateOf(Calendar.getInstance().apply { timeInMillis = selectedDate.timeInMillis }) }

    val context = LocalContext.current

    // Filter tasks for selected date
    val filteredTasks = tasks.filter { task ->
        val taskCal = Calendar.getInstance().apply { timeInMillis = task.dueDate }
        taskCal.get(Calendar.YEAR) == selectedDate.get(Calendar.YEAR) &&
        taskCal.get(Calendar.DAY_OF_YEAR) == selectedDate.get(Calendar.DAY_OF_YEAR)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Calendário", fontWeight = FontWeight.Black) },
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
                Icon(Icons.Default.Add, contentDescription = "Adicionar Tarefa")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            item {
                // Month Selector
                MonthHeader(
                    currentMonth = currentMonth,
                    onMonthChange = { newMonth -> currentMonth = newMonth }
                )

                // Calendar Grid
                CalendarGrid(
                    currentMonth = currentMonth,
                    selectedDate = selectedDate,
                    onDateSelected = { viewModel.selectDate(it) },
                    tasks = tasks
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Tarefas para ${SimpleDateFormat("dd 'de' MMMM", Locale("pt", "BR")).format(selectedDate.time)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LovePink,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            if (filteredTasks.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Nenhuma tarefa para este dia. ❤️", color = Color.Gray)
                    }
                }
            } else {
                items(filteredTasks) { task ->
                    CalendarTaskItem(
                        task = task,
                        myName = myName,
                        onToggle = { viewModel.toggleTaskCompletion(task.uuid, task.isCompleted) },
                        onEdit = { editingTask = it },
                        onDelete = { viewModel.deleteTask(it.uuid) }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
            
            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        if (showAddDialog) {
            AddTaskDialog(
                selectedDate = selectedDate,
                myName = myName,
                partnerName = partnerName,
                onDismiss = { showAddDialog = false },
                onConfirm = { title, desc, assignedTo, mediaPath, linkUrl ->
                    viewModel.addTask(title, desc, selectedDate, assignedTo, mediaPath, linkUrl)
                    showAddDialog = false
                }
            )
        }

        if (editingTask != null) {
            AddTaskDialog(
                selectedDate = Calendar.getInstance().apply { timeInMillis = editingTask!!.dueDate },
                initialTitle = editingTask!!.title,
                initialDesc = editingTask!!.description,
                initialAssignedTo = editingTask!!.assignedTo,
                initialMediaPath = editingTask!!.mediaPath,
                initialLinkUrl = editingTask!!.linkUrl,
                myName = myName,
                partnerName = partnerName,
                onDismiss = { editingTask = null },
                onConfirm = { title, desc, assignedTo, mediaPath, linkUrl ->
                    viewModel.updateTask(editingTask!!.uuid, title, desc, selectedDate, assignedTo, mediaPath, linkUrl)
                    editingTask = null
                }
            )
        }
    }
}

@Composable
fun MonthHeader(currentMonth: Calendar, onMonthChange: (Calendar) -> Unit) {
    val monthName = SimpleDateFormat("MMMM yyyy", Locale("pt", "BR")).format(currentMonth.time)
        .replaceFirstChar { it.uppercase() }

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = {
            val newMonth = (currentMonth.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            onMonthChange(newMonth)
        }) {
            Icon(Icons.Default.ChevronLeft, contentDescription = "Mês Anterior")
        }

        Text(
            text = monthName,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.primary
        )

        IconButton(onClick = {
            val newMonth = (currentMonth.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
            onMonthChange(newMonth)
        }) {
            Icon(Icons.Default.ChevronRight, contentDescription = "Próximo Mês")
        }
    }
}

@Composable
fun CalendarGrid(
    currentMonth: Calendar,
    selectedDate: Calendar,
    onDateSelected: (Calendar) -> Unit,
    tasks: List<CalendarTask>
) {
    val daysInMonth = currentMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = (currentMonth.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }.get(Calendar.DAY_OF_WEEK)
    
    val weekDays = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")

    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            weekDays.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        var currentDay = 1
        for (i in 0..5) { // Max 6 weeks
            Row(modifier = Modifier.fillMaxWidth()) {
                for (j in 1..7) {
                    val cellIndex = i * 7 + j
                    if (cellIndex < firstDayOfWeek || currentDay > daysInMonth) {
                        Spacer(modifier = Modifier.weight(1f).height(48.dp))
                    } else {
                        val date = (currentMonth.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, currentDay) }
                        val isSelected = date.get(Calendar.YEAR) == selectedDate.get(Calendar.YEAR) &&
                                       date.get(Calendar.DAY_OF_YEAR) == selectedDate.get(Calendar.DAY_OF_YEAR)
                        val isToday = date.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR) &&
                                    date.get(Calendar.DAY_OF_YEAR) == Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                        
                        val hasTasks = tasks.any { task ->
                            val taskCal = Calendar.getInstance().apply { timeInMillis = task.dueDate }
                            taskCal.get(Calendar.YEAR) == date.get(Calendar.YEAR) &&
                            taskCal.get(Calendar.DAY_OF_YEAR) == date.get(Calendar.DAY_OF_YEAR)
                        }

                        DayCell(
                            day = currentDay,
                            isSelected = isSelected,
                            isToday = isToday,
                            hasTasks = hasTasks,
                            modifier = Modifier.weight(1f),
                            onClick = { onDateSelected(date) }
                        )
                        currentDay++
                    }
                }
            }
            if (currentDay > daysInMonth) break
        }
    }
}

@Composable
fun DayCell(
    day: Int,
    isSelected: Boolean,
    isToday: Boolean,
    hasTasks: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isSelected -> LovePink
                    isToday -> LovePink.copy(alpha = 0.2f)
                    else -> Color.Transparent
                }
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = day.toString(),
                color = if (isSelected) Color.White else if (isToday) LovePink else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                fontSize = 16.sp
            )
            if (hasTasks) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else LovePink)
                )
            }
        }
    }
}

@Composable
fun CalendarTaskItem(task: CalendarTask, myName: String, onToggle: () -> Unit, onEdit: (CalendarTask) -> Unit, onDelete: (CalendarTask) -> Unit) {
    val backgroundColor = if (task.isCompleted) LoveBlue.copy(alpha = 0.1f) else LovePeach.copy(alpha = 0.2f)
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val uriHandler = LocalUriHandler.current
    val isCreator = task.creatorName == myName || task.creatorName == "Eu" || (myName == "" && task.creatorName == "Eu")

    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (task.isCompleted) Color(0xFF4CAF50) else LovePink
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (task.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                        )
                    )
                    if (task.description.isNotBlank()) {
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }

                    if (task.assignedTo != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp).background(LovePink.copy(0.1f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                Icons.Default.Person,
                                null,
                                modifier = Modifier.size(12.dp),
                                tint = LovePink
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Para: ${task.assignedTo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LovePink,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (task.mediaPath != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        AsyncImage(
                            model = File(task.mediaPath),
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    if (task.linkUrl != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = task.linkUrl,
                            color = Color(0xFF2196F3),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.clickable { uriHandler.openUri(task.linkUrl) },
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (task.creatorPhotoPath != null) {
                            AsyncImage(
                                model = File(task.creatorPhotoPath),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(LovePink.copy(alpha = 0.5f)))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${task.creatorName} • ${timeFormatter.format(Date(task.timestamp))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray
                        )
                    }
                }

                var showMenu by remember { mutableStateOf(false) }
                if (isCreator) {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.Gray)
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Editar") },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                onClick = { showMenu = false; onEdit(task) }
                            )
                            DropdownMenuItem(
                                text = { Text("Excluir", color = Color.Red) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color.Red) },
                                onClick = { showMenu = false; onDelete(task) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddTaskDialog(
    selectedDate: Calendar, 
    initialTitle: String = "",
    initialDesc: String = "",
    initialAssignedTo: String? = null,
    initialMediaPath: String? = null,
    initialLinkUrl: String? = null,
    myName: String = "Eu",
    partnerName: String = "Parceiro",
    onDismiss: () -> Unit, 
    onConfirm: (String, String, String?, String?, String?) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var desc by remember { mutableStateOf(initialDesc) }
    var assignedTo by remember { mutableStateOf(initialAssignedTo) }
    var mediaPath by remember { mutableStateOf(initialMediaPath) }
    var linkUrl by remember { mutableStateOf(initialLinkUrl ?: "") }
    
    val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    val context = LocalContext.current
    var showCamera by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val file = File(context.filesDir, "calendar_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(it)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            mediaPath = file.absolutePath
        }
    }

    if (showCamera) {
        Dialog(onDismissRequest = { showCamera = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            CustomCameraScreen(
                onMediaCaptured = { uri, _ ->
                    mediaPath = uri.path
                    showCamera = false
                },
                onBack = { showCamera = false }
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { 
            Column {
                Text(if (initialTitle.isEmpty()) "Nova Tarefa" else "Editar Tarefa", fontWeight = FontWeight.Black)
                Text(
                    "Para o dia ${dateFormatter.format(selectedDate.time)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LovePink
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("O que precisa ser feito?") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Mais detalhes (opcional)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it },
                    label = { Text("Link clicável (opcional)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Atribuir a:", style = MaterialTheme.typography.labelMedium, color = LovePink, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = assignedTo == null,
                        onClick = { assignedTo = null },
                        label = { Text("Ambos") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LovePink, selectedLabelColor = Color.White)
                    )
                    FilterChip(
                        selected = assignedTo == myName,
                        onClick = { assignedTo = myName },
                        label = { Text("Eu") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LovePink, selectedLabelColor = Color.White)
                    )
                    FilterChip(
                        selected = assignedTo == partnerName,
                        onClick = { assignedTo = partnerName },
                        label = { Text(partnerName) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LovePink, selectedLabelColor = Color.White)
                    )
                }
                
                if (mediaPath != null) {
                    Box(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                        AsyncImage(
                            model = File(mediaPath!!),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                        IconButton(onClick = { mediaPath = null }, modifier = Modifier.align(Alignment.TopEnd).background(Color.Black.copy(0.5f), CircleShape).size(24.dp)) {
                            Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { galleryLauncher.launch("image/*") }) {
                        Icon(Icons.Default.PhotoLibrary, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Galeria")
                    }
                    TextButton(onClick = { showCamera = true }) {
                        Icon(Icons.Default.CameraAlt, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Câmera")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onConfirm(title, desc, assignedTo, mediaPath, if (linkUrl.isBlank()) null else linkUrl) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = LovePink)
            ) {
                Text(if (initialTitle.isEmpty()) "Compartilhar" else "Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}
