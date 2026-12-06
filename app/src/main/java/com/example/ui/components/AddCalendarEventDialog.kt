package com.example.ui.components

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EventRecurrenceType
import com.example.data.model.FamilyMember
import com.example.data.model.SafeZone
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddCalendarEventDialog(
    isOpen: Boolean,
    members: List<FamilyMember>,
    safeZones: List<SafeZone>,
    onSave: (
        title: String,
        description: String,
        dateMillis: Long,
        timeString: String,
        endTimeString: String?,
        recurrenceType: EventRecurrenceType,
        recurrenceDaysOfWeek: List<Int>,
        locationName: String?,
        safeZoneId: String?,
        assignedMemberId: String?,
        assignedMemberName: String?,
        invitedMemberIds: List<String>,
        invitedMemberNames: List<String>,
        category: String,
        reminderEnabled: Boolean,
        reminderMinutesBefore: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    var activeTimeTarget by remember { mutableStateOf("START") } // "START" or "END"

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var timeString by remember { mutableStateOf("17:00") }
    var endTimeString by remember { mutableStateOf("18:00") }
    var selectedCategory by remember { mutableStateOf("Escola") }
    var reminderEnabled by remember { mutableStateOf(true) }
    var reminderMinutesBefore by remember { mutableStateOf(15) }

    // Recurrence State
    var selectedRecurrenceType by remember { mutableStateOf(EventRecurrenceType.NONE) }
    // Days of week: Calendar.MONDAY (2), TUESDAY (3), WEDNESDAY (4), THURSDAY (5), FRIDAY (6), SATURDAY (7), SUNDAY (1)
    // Default to Monday (2) for weekly events as requested by user ("todas as segundas tal coisa")
    var selectedDaysOfWeek by remember { mutableStateOf(setOf(Calendar.MONDAY)) }

    var selectedMember by remember { mutableStateOf<FamilyMember?>(members.firstOrNull()) }
    var invitedMemberIds by remember { mutableStateOf(members.map { it.id }.toSet()) }
    var selectedZone by remember { mutableStateOf<SafeZone?>(safeZones.firstOrNull()) }
    var customLocation by remember { mutableStateOf("") }

    var memberDropdownExpanded by remember { mutableStateOf(false) }
    var zoneDropdownExpanded by remember { mutableStateOf(false) }

    val categories = listOf("Escola", "Saúde", "Esporte", "Lazer", "Rotina", "Geral")

    // Days definition
    val daysList = listOf(
        Triple(Calendar.MONDAY, "Seg", "Segunda-feira"),
        Triple(Calendar.TUESDAY, "Ter", "Terça-feira"),
        Triple(Calendar.WEDNESDAY, "Qua", "Quarta-feira"),
        Triple(Calendar.THURSDAY, "Qui", "Quinta-feira"),
        Triple(Calendar.FRIDAY, "Sex", "Sexta-feira"),
        Triple(Calendar.SATURDAY, "Sáb", "Sábado"),
        Triple(Calendar.SUNDAY, "Dom", "Domingo")
    )

    val dateFormat = remember { SimpleDateFormat("dd 'de' MMMM, yyyy", Locale("pt", "BR")) }
    val currentDateFormatted = remember { dateFormat.format(Date()) }

    // Live recurrence summary
    val recurrenceSummary = remember(selectedRecurrenceType, selectedDaysOfWeek, timeString, endTimeString) {
        val timeInterval = if (endTimeString.isNotBlank()) "das $timeString às $endTimeString" else "às $timeString"
        when (selectedRecurrenceType) {
            EventRecurrenceType.NONE -> "Compromisso pontual agendado para $timeInterval"
            EventRecurrenceType.DAILY -> "🔁 Repete todos os dias $timeInterval"
            EventRecurrenceType.WORKDAYS -> "🔁 Repete de Segunda a Sexta $timeInterval"
            EventRecurrenceType.MONTHLY -> "🔁 Repete mensalmente nesta data $timeInterval"
            EventRecurrenceType.WEEKLY -> {
                if (selectedDaysOfWeek.isEmpty()) {
                    "Selecione pelo menos um dia da semana para a repetição"
                } else if (selectedDaysOfWeek.size == 1 && selectedDaysOfWeek.contains(Calendar.MONDAY)) {
                    "🔁 Repete toda Segunda-feira $timeInterval"
                } else if (selectedDaysOfWeek.size == 1) {
                    val dayName = daysList.find { it.first == selectedDaysOfWeek.first() }?.third ?: "dia"
                    "🔁 Repete todo(a) $dayName $timeInterval"
                } else {
                    val daysNames = daysList.filter { selectedDaysOfWeek.contains(it.first) }.joinToString(", ") { it.second }
                    "🔁 Repete semanalmente: $daysNames $timeInterval"
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Novo Compromisso da Família", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título (ex: Natação do Lucas, Carona)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Date indication
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📅 Data de Início:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = currentDateFormatted,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // COMPONENTE ROLÁVEL DE HORÁRIOS (ROTAÇÃO E SELEÇÃO SEM DIGITAÇÃO)
                val targetTimeValue = if (activeTimeTarget == "START") timeString else endTimeString
                val (currentHour, currentMinute) = remember(targetTimeValue) {
                    parseHourMinute(targetTimeValue, if (activeTimeTarget == "START") 17 else 18, 0)
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "⏰ Relógio Rolável",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Gire os tambores ou use as setas sem digitar",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Botão secundário para seletor circular nativo do sistema
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clickable {
                                        val (h, m) = parseHourMinute(if (activeTimeTarget == "START") timeString else endTimeString, 12, 0)
                                        TimePickerDialog(
                                            context,
                                            { _, selectedH, selectedM ->
                                                val formatted = formatHourMinute(selectedH, selectedM)
                                                if (activeTimeTarget == "START") timeString = formatted else endTimeString = formatted
                                            },
                                            h,
                                            m,
                                            true
                                        ).show()
                                    }
                                    .testTag("open_system_time_picker_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Sistema",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Cards Seletores de Início e Término
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isStartActive = activeTimeTarget == "START"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isStartActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isStartActive) 2.dp else 1.dp,
                                    color = if (isStartActive) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { activeTimeTarget = "START" }
                                    .testTag("target_start_time_card")
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "⏰ Horário de Início",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isStartActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isStartActive) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = timeString,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.sp,
                                        color = if (isStartActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isStartActive) "● Girando início" else "Toque para alternar",
                                        fontSize = 10.sp,
                                        fontWeight = if (isStartActive) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isStartActive) MaterialTheme.colorScheme.primary else Color.Gray
                                    )
                                }
                            }

                            val isEndActive = activeTimeTarget == "END"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isEndActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isEndActive) 2.dp else 1.dp,
                                    color = if (isEndActive) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { activeTimeTarget = "END" }
                                    .testTag("target_end_time_card")
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "🏁 Horário de Término",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isEndActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isEndActive) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = endTimeString,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.sp,
                                        color = if (isEndActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isEndActive) "● Girando término" else "Toque para alternar",
                                        fontSize = 10.sp,
                                        fontWeight = if (isEndActive) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isEndActive) MaterialTheme.colorScheme.primary else Color.Gray
                                    )
                                }
                            }
                        }

                        // Indicador de Duração
                        val durationText = remember(timeString, endTimeString) {
                            calculateDurationString(timeString, endTimeString)
                        }
                        if (durationText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = durationText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // COMPONENTE DO TAMBOR ROLÁVEL (HORAS E MINUTOS)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (activeTimeTarget == "START") "Ajustando Horário de INÍCIO:" else "Ajustando Horário de TÉRMINO:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    // Tambor Rolável de Horas (00 a 23)
                                    RollerWheelDrum(
                                        currentValue = currentHour,
                                        maxValue = 23,
                                        label = "HORA",
                                        onValueChange = { newHour ->
                                            val updated = formatHourMinute(newHour, currentMinute)
                                            if (activeTimeTarget == "START") timeString = updated else endTimeString = updated
                                        },
                                        testTagPrefix = "hour_roller"
                                    )

                                    // Separador ":"
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = ":",
                                            fontSize = 32.sp,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    // Tambor Rolável de Minutos (00 a 59)
                                    RollerWheelDrum(
                                        currentValue = currentMinute,
                                        maxValue = 59,
                                        label = "MINUTO",
                                        onValueChange = { newMinute ->
                                            val updated = formatHourMinute(currentHour, newMinute)
                                            if (activeTimeTarget == "START") timeString = updated else endTimeString = updated
                                        },
                                        testTagPrefix = "minute_roller"
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Destaque visual do Turno (Manhã, Tarde, Noite)
                        val eventShiftInfo = remember(timeString) {
                            val hour = timeString.split(":").firstOrNull()?.trim()?.toIntOrNull() ?: 12
                            when (hour) {
                                in 5..11 -> Triple("🌅 Turno da Manhã", "05:00 às 11:59", Color(0xFFF59E0B))
                                in 12..17 -> Triple("☀️ Turno da Tarde", "12:00 às 17:59", Color(0xFF0284C7))
                                else -> Triple("🌙 Turno da Noite", "18:00 às 04:59", Color(0xFF7C3AED))
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = eventShiftInfo.third.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, eventShiftInfo.third.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = eventShiftInfo.first,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = eventShiftInfo.third
                                )
                                Text(
                                    text = eventShiftInfo.second,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Atalhos de Turnos Rápidos
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("🌅 Manhã", "07:30", "08:30"),
                                Triple("☀️ Tarde", "13:30", "14:30"),
                                Triple("🌙 Noite", "19:00", "20:00")
                            ).forEach { (label, startT, endT) ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            timeString = startT
                                            endTimeString = endT
                                        }
                                ) {
                                    Text(
                                        text = "$label $startT",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // RECURRENCE SECTION
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selectedRecurrenceType != EventRecurrenceType.NONE)
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Repeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Recorrência / Repetição",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Recurrence Type Chips
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EventRecurrenceType.values().forEach { recType ->
                                val isSelected = selectedRecurrenceType == recType
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedRecurrenceType = recType
                                        if (recType == EventRecurrenceType.WORKDAYS) {
                                            selectedDaysOfWeek = setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
                                        } else if (recType == EventRecurrenceType.WEEKLY && selectedDaysOfWeek.isEmpty()) {
                                            selectedDaysOfWeek = setOf(Calendar.MONDAY)
                                        }
                                    },
                                    label = { Text(recType.shortLabel, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        // If WEEKLY recurrence: Show Days of the Week Selector
                        if (selectedRecurrenceType == EventRecurrenceType.WEEKLY) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Dias da Semana (toque para selecionar):",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // Quick preset shortcut for "Toda Segunda"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedDaysOfWeek == setOf(Calendar.MONDAY),
                                    onClick = { selectedDaysOfWeek = setOf(Calendar.MONDAY) },
                                    label = { Text("⚡ Toda Segunda", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                )
                                FilterChip(
                                    selected = selectedDaysOfWeek == setOf(Calendar.MONDAY, Calendar.WEDNESDAY),
                                    onClick = { selectedDaysOfWeek = setOf(Calendar.MONDAY, Calendar.WEDNESDAY) },
                                    label = { Text("Seg & Qua", fontSize = 10.sp) }
                                )
                                FilterChip(
                                    selected = selectedDaysOfWeek == setOf(Calendar.TUESDAY, Calendar.THURSDAY),
                                    onClick = { selectedDaysOfWeek = setOf(Calendar.TUESDAY, Calendar.THURSDAY) },
                                    label = { Text("Ter & Qui", fontSize = 10.sp) }
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Day of week pill buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                daysList.forEach { (calDay, shortName, _) ->
                                    val isDaySelected = selectedDaysOfWeek.contains(calDay)
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isDaySelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (isDaySelected) MaterialTheme.colorScheme.primary else Color.LightGray,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                selectedDaysOfWeek = if (isDaySelected) {
                                                    if (selectedDaysOfWeek.size > 1) selectedDaysOfWeek - calDay else selectedDaysOfWeek
                                                } else {
                                                    selectedDaysOfWeek + calDay
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = shortName,
                                            fontWeight = if (isDaySelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 11.sp,
                                            color = if (isDaySelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Dynamic Recurrence Summary Banner
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = recurrenceSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Category Chips
                Text("Categoria:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Multi-Participant Selection Section
                Text("👥 Participantes do Compromisso:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Selecione quem irá participar (ex: Mãe e Filho irão juntos à escola):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    members.forEach { m ->
                        val isSelected = invitedMemberIds.contains(m.id)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                invitedMemberIds = if (isSelected) {
                                    if (invitedMemberIds.size > 1) invitedMemberIds - m.id else invitedMemberIds
                                } else {
                                    invitedMemberIds + m.id
                                }
                            },
                            label = {
                                Text(
                                    text = "${m.name} (${m.relationship})",
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(
                                                runCatching { Color(android.graphics.Color.parseColor(m.avatarColorHex)) }.getOrDefault(Color.Gray),
                                                CircleShape
                                            )
                                    )
                                }
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { invitedMemberIds = members.map { it.id }.toSet() },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("Toda a Família", fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Safe Zone / Location selection
                ExposedDropdownMenuBox(
                    expanded = zoneDropdownExpanded,
                    onExpandedChange = { zoneDropdownExpanded = !zoneDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedZone?.name ?: if (customLocation.isNotBlank()) customLocation else "Outro Local",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Local / Zona Segura") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = zoneDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = zoneDropdownExpanded,
                        onDismissRequest = { zoneDropdownExpanded = false }
                    ) {
                        safeZones.forEach { z ->
                            DropdownMenuItem(
                                text = { Text("🛡️ ${z.name} (${z.category})") },
                                onClick = {
                                    selectedZone = z
                                    zoneDropdownExpanded = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("✏️ Outro endereço personalizado") },
                            onClick = {
                                selectedZone = null
                                zoneDropdownExpanded = false
                            }
                        )
                    }
                }

                if (selectedZone == null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customLocation,
                        onValueChange = { customLocation = it },
                        label = { Text("Nome do local ou endereço") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Observações (opcional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Reminder Push Notification Toggle for Participants
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (reminderEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🔔 Disparar Alerta aos Participantes (Ambos Recebem)",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                val participantsList = members.filter { invitedMemberIds.contains(it.id) }.map { it.name }
                                val targetNames = if (participantsList.isNotEmpty()) participantsList.joinToString(", ") else "Participantes selecionados"
                                Text(
                                    text = if (reminderEnabled) "✓ Ambos receberão alarme e notificação: $targetNames" else "🔕 Sem alertas (apenas registrado na agenda, sem alarme)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (reminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = reminderEnabled,
                                onCheckedChange = { reminderEnabled = it }
                            )
                        }

                        if (reminderEnabled) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Avisar com antecedência de:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0, 10, 15, 30, 60).forEach { mins ->
                                    val isSelected = reminderMinutesBefore == mins
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.clickable { reminderMinutesBefore = mins }
                                    ) {
                                        Text(
                                            text = when (mins) {
                                                0 -> "Na hora"
                                                60 -> "1h antes"
                                                else -> "$mins min"
                                            },
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val loc = selectedZone?.name ?: customLocation.ifBlank { null }
                        val finalInvitedIds = if (invitedMemberIds.isNotEmpty()) invitedMemberIds.toList() else listOfNotNull(selectedMember?.id)
                        val finalInvitedNames = members.filter { finalInvitedIds.contains(it.id) }.map { it.name }
                        val finalDays = if (selectedRecurrenceType == EventRecurrenceType.WEEKLY) {
                            selectedDaysOfWeek.toList()
                        } else if (selectedRecurrenceType == EventRecurrenceType.WORKDAYS) {
                            listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
                        } else {
                            emptyList()
                        }

                        onSave(
                            title,
                            description,
                            System.currentTimeMillis(),
                            timeString,
                            endTimeString.ifBlank { null },
                            selectedRecurrenceType,
                            finalDays,
                            loc,
                            selectedZone?.id,
                            finalInvitedIds.firstOrNull(),
                            if (finalInvitedNames.size > 1) finalInvitedNames.joinToString(", ") else finalInvitedNames.firstOrNull() ?: "Toda a Família",
                            finalInvitedIds,
                            finalInvitedNames,
                            selectedCategory,
                            reminderEnabled,
                            reminderMinutesBefore
                        )
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank() && (selectedRecurrenceType != EventRecurrenceType.WEEKLY || selectedDaysOfWeek.isNotEmpty()),
                modifier = Modifier.testTag("save_calendar_event_button")
            ) {
                Text("Adicionar à Agenda")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Componente de Tambor Rolável (Wheel Drum) que permite ao usuário rolar
 * números verticalmente arrastando com o dedo, tocando nos números visíveis
 * ou usando as setas para cima/baixo sem precisar digitar nada no teclado.
 */
@Composable
private fun RollerWheelDrum(
    currentValue: Int,
    maxValue: Int,
    label: String,
    onValueChange: (Int) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val totalCount = maxValue + 1
    val prevValue = (currentValue - 1 + totalCount) % totalCount
    val nextValue = (currentValue + 1) % totalCount

    var accumulatedDrag by remember { mutableStateOf(0f) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // Rótulo da coluna (HORA / MINUTO)
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 0.5.sp
        )

        Spacer(modifier = Modifier.height(3.dp))

        // Botão para rolar/incrementar ▲
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier
                .size(34.dp)
                .clickable { onValueChange(nextValue) }
                .testTag("${testTagPrefix}_up_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = "Aumentar $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Cilindro do Tambor Rolável (Arrastável com o dedo)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier
                .width(82.dp)
                .pointerInput(currentValue) {
                    detectVerticalDragGestures(
                        onDragEnd = { accumulatedDrag = 0f },
                        onDragCancel = { accumulatedDrag = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            accumulatedDrag += dragAmount
                            val threshold = 26f
                            if (accumulatedDrag <= -threshold) {
                                onValueChange(nextValue)
                                accumulatedDrag = 0f
                            } else if (accumulatedDrag >= threshold) {
                                onValueChange(prevValue)
                                accumulatedDrag = 0f
                            }
                        }
                    )
                }
                .testTag("${testTagPrefix}_drum")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                // Número anterior (superior) - toque direto para selecionar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clickable { onValueChange(prevValue) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = String.format(Locale.getDefault(), "%02d", prevValue),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                }

                // Número central (selecionado em destaque com lente)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "%02d", currentValue),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                    }
                }

                // Número posterior (inferior) - toque direto para selecionar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clickable { onValueChange(nextValue) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = String.format(Locale.getDefault(), "%02d", nextValue),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Botão para rolar/decrementar ▼
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier
                .size(34.dp)
                .clickable { onValueChange(prevValue) }
                .testTag("${testTagPrefix}_down_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "Diminuir $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Funções auxiliares para manipulação e formatação de horários
 */
private fun parseHourMinute(timeStr: String, defaultH: Int = 12, defaultM: Int = 0): Pair<Int, Int> {
    return try {
        val parts = timeStr.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: defaultH
        val m = parts.getOrNull(1)?.take(2)?.toIntOrNull()?.coerceIn(0, 59) ?: defaultM
        Pair(h, m)
    } catch (_: Exception) {
        Pair(defaultH, defaultM)
    }
}

private fun formatHourMinute(hour: Int, minute: Int): String {
    val h = hour.coerceIn(0, 23)
    val m = minute.coerceIn(0, 59)
    return String.format(Locale.getDefault(), "%02d:%02d", h, m)
}

private fun addMinutesToTime(timeStr: String, deltaMinutes: Int): String {
    val (h, m) = parseHourMinute(timeStr, 12, 0)
    var totalMinutes = (h * 60 + m + deltaMinutes) % (24 * 60)
    if (totalMinutes < 0) totalMinutes += (24 * 60)
    val newH = totalMinutes / 60
    val newM = totalMinutes % 60
    return formatHourMinute(newH, newM)
}

private fun calculateDurationString(startStr: String, endStr: String): String {
    if (endStr.isBlank()) return ""
    return try {
        val (sh, sm) = parseHourMinute(startStr, 0, 0)
        val (eh, em) = parseHourMinute(endStr, 0, 0)
        val startMin = sh * 60 + sm
        var endMin = eh * 60 + em
        if (endMin < startMin) {
            endMin += 24 * 60 // dia seguinte
        }
        val diffMin = endMin - startMin
        val hours = diffMin / 60
        val mins = diffMin % 60
        if (hours > 0 && mins > 0) {
            "⏱ Duração: ${hours}h ${mins}min"
        } else if (hours > 0) {
            "⏱ Duração: ${hours} hora" + if (hours > 1) "s" else ""
        } else {
            "⏱ Duração: ${mins} minutos"
        }
    } catch (_: Exception) {
        ""
    }
}
