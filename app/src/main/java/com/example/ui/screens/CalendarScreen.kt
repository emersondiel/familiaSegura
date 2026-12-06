package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EventRecurrenceType
import com.example.data.model.FamilyCalendarEvent
import com.example.viewmodel.FamilyUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class DayShift(val label: String, val icon: String, val timeRange: String, val tintColor: Color) {
    MORNING("Manhã", "🌅", "05:00 às 11:59", Color(0xFFF59E0B)),
    AFTERNOON("Tarde", "☀️", "12:00 às 17:59", Color(0xFF0284C7)),
    NIGHT("Noite", "🌙", "18:00 às 04:59", Color(0xFF7C3AED))
}

fun getEventShift(timeString: String): DayShift {
    val hour = timeString.split(":").firstOrNull()?.trim()?.toIntOrNull() ?: 12
    return when (hour) {
        in 5..11 -> DayShift.MORNING
        in 12..17 -> DayShift.AFTERNOON
        else -> DayShift.NIGHT
    }
}

enum class AgendaViewTab(val label: String, val iconText: String) {
    TODAY("Hoje", "☀️"),
    WEEK("Semana", "📆"),
    ALL("Todos", "📋")
}

@Composable
fun CalendarScreen(
    state: FamilyUiState,
    onOpenAddEvent: () -> Unit,
    onToggleCompleted: (String, Boolean) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onTriggerTestReminder: (FamilyCalendarEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(AgendaViewTab.TODAY) }
    var selectedShiftFilter by remember { mutableStateOf<DayShift?>(null) }
    var selectedWeekShiftFilter by remember { mutableStateOf<DayShift?>(null) }

    // Day navigation offset (0 = today, +1 = tomorrow, -1 = yesterday)
    var dayOffset by remember { mutableIntStateOf(0) }

    // Week navigation offset (0 = current week, +1 = next week, -1 = prev week)
    var weekOffset by remember { mutableIntStateOf(0) }
    var selectedWeekDayIndex by remember { mutableStateOf<Int?>(null) } // 0..6 or null for entire week view

    // All events filter
    var selectedFilter by remember { mutableStateOf("TODOS") }

    val filteredAllEvents = remember(state.calendarEvents, selectedFilter, selectedShiftFilter) {
        val byCat = when (selectedFilter) {
            "TODOS" -> state.calendarEvents
            "RECORRENTES" -> state.calendarEvents.filter { it.isRecurring }
            "PONTUAIS" -> state.calendarEvents.filter { !it.isRecurring }
            else -> state.calendarEvents.filter { it.category.equals(selectedFilter, ignoreCase = true) }
        }
        if (selectedShiftFilter != null) {
            byCat.filter { getEventShift(it.timeString) == selectedShiftFilter }
        } else {
            byCat
        }
    }

    // Target Calendar for Today tab
    val currentDayCal = remember(dayOffset) {
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
    }

    // Events matching current selected day in Today tab
    val eventsForSelectedDay = remember(state.calendarEvents, currentDayCal) {
        state.calendarEvents
            .filter { isEventOnCalendarDay(it, currentDayCal) }
            .sortedBy { it.timeString }
    }

    val morningEvents = remember(eventsForSelectedDay) { eventsForSelectedDay.filter { getEventShift(it.timeString) == DayShift.MORNING } }
    val afternoonEvents = remember(eventsForSelectedDay) { eventsForSelectedDay.filter { getEventShift(it.timeString) == DayShift.AFTERNOON } }
    val nightEvents = remember(eventsForSelectedDay) { eventsForSelectedDay.filter { getEventShift(it.timeString) == DayShift.NIGHT } }

    // Week dates for Week tab (7 days starting Monday)
    val weekDates = remember(weekOffset) {
        getWeekDates(weekOffset)
    }

    val fullDayFormat = remember { SimpleDateFormat("EEEE, dd 'de' MMMM", Locale("pt", "BR")) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenAddEvent,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_calendar_event_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Novo Evento")
            }
        },
        modifier = modifier.fillMaxSize()
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(10.dp))

                // TOP SEGMENTED VIEW TAB SWITCHER
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AgendaViewTab.values().forEach { tab ->
                            val isSelected = selectedTab == tab
                            val count = when (tab) {
                                AgendaViewTab.TODAY -> eventsForSelectedDay.size
                                AgendaViewTab.WEEK -> weekDates.sumOf { dCal -> state.calendarEvents.count { isEventOnCalendarDay(it, dCal) } }
                                AgendaViewTab.ALL -> state.calendarEvents.size
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedTab = tab }
                                    .testTag("agenda_tab_${tab.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${tab.iconText} ${tab.label}",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                    if (count > 0) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isSelected) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                            modifier = Modifier.size(18.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = count.toString(),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 1: VISÃO RESUMIDA DO DIA (HOJE)
            if (selectedTab == AgendaViewTab.TODAY) {
                item {
                    val dayFormatted = fullDayFormat.format(currentDayCal.time).replaceFirstChar { it.uppercase() }
                    val isTodaySelected = dayOffset == 0

                    // Day Navigation Bar
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { dayOffset -= 1 },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ChevronLeft, contentDescription = "Dia Anterior")
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (isTodaySelected) "☀️ Hoje" else if (dayOffset == 1) "Amanhã" else if (dayOffset == -1) "Ontem" else "Dia Selecionado",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (!isTodaySelected) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.clickable { dayOffset = 0 }
                                            ) {
                                                Text(
                                                    text = "Ir para Hoje",
                                                    fontSize = 10.sp,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = dayFormatted,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                IconButton(
                                    onClick = { dayOffset += 1 },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ChevronRight, contentDescription = "Próximo Dia")
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Day Stats Banner
                            val completedCount = eventsForSelectedDay.count { it.isCompleted }
                            val pendingCount = eventsForSelectedDay.size - completedCount

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "📋 Total: ${eventsForSelectedDay.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "⏳ Pendentes: $pendingCount",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (pendingCount > 0) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "✅ Feitos: $completedCount",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (completedCount > 0) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (eventsForSelectedDay.isEmpty()) {
                    item {
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("🏖️", fontSize = 42.sp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Dia Livre! Nenhum compromisso",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Não há atividades agendadas ou rotinas para esta data.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(onClick = onOpenAddEvent) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Agendar para este dia")
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Cronograma por Turnos (${eventsForSelectedDay.size} atividades):",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            // Shift Filter Chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedShiftFilter == null,
                                    onClick = { selectedShiftFilter = null },
                                    label = { Text("Todos (${eventsForSelectedDay.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                )
                                FilterChip(
                                    selected = selectedShiftFilter == DayShift.MORNING,
                                    onClick = { selectedShiftFilter = if (selectedShiftFilter == DayShift.MORNING) null else DayShift.MORNING },
                                    label = { Text("🌅 Manhã (${morningEvents.size})", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = selectedShiftFilter == DayShift.AFTERNOON,
                                    onClick = { selectedShiftFilter = if (selectedShiftFilter == DayShift.AFTERNOON) null else DayShift.AFTERNOON },
                                    label = { Text("☀️ Tarde (${afternoonEvents.size})", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = selectedShiftFilter == DayShift.NIGHT,
                                    onClick = { selectedShiftFilter = if (selectedShiftFilter == DayShift.NIGHT) null else DayShift.NIGHT },
                                    label = { Text("🌙 Noite (${nightEvents.size})", fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    // 🌅 TURNO DA MANHÃ
                    if (selectedShiftFilter == null || selectedShiftFilter == DayShift.MORNING) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DayShift.MORNING.tintColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, DayShift.MORNING.tintColor.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("🌅", fontSize = 20.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "Turno da Manhã",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "05:00 às 11:59",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = DayShift.MORNING.tintColor.copy(alpha = 0.25f)
                                    ) {
                                        Text(
                                            text = if (morningEvents.isEmpty()) "Sem eventos" else "${morningEvents.size} evento(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = DayShift.MORNING.tintColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (morningEvents.isNotEmpty()) {
                            items(morningEvents) { event ->
                                FamilyCalendarEventCard(
                                    event = event,
                                    onToggleCompleted = onToggleCompleted,
                                    onToggleReminder = onToggleReminder,
                                    onTriggerTestReminder = onTriggerTestReminder,
                                    onDeleteEvent = onDeleteEvent,
                                    onExportToCalendar = { addEventToDeviceCalendar(context, it) }
                                )
                            }
                        } else if (selectedShiftFilter == DayShift.MORNING) {
                            item {
                                Text(
                                    text = "Nenhum compromisso agendado para o turno da manhã.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)
                                )
                            }
                        }
                    }

                    // ☀️ TURNO DA TARDE
                    if (selectedShiftFilter == null || selectedShiftFilter == DayShift.AFTERNOON) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DayShift.AFTERNOON.tintColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, DayShift.AFTERNOON.tintColor.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("☀️", fontSize = 20.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "Turno da Tarde",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "12:00 às 17:59",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = DayShift.AFTERNOON.tintColor.copy(alpha = 0.25f)
                                    ) {
                                        Text(
                                            text = if (afternoonEvents.isEmpty()) "Sem eventos" else "${afternoonEvents.size} evento(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = DayShift.AFTERNOON.tintColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (afternoonEvents.isNotEmpty()) {
                            items(afternoonEvents) { event ->
                                FamilyCalendarEventCard(
                                    event = event,
                                    onToggleCompleted = onToggleCompleted,
                                    onToggleReminder = onToggleReminder,
                                    onTriggerTestReminder = onTriggerTestReminder,
                                    onDeleteEvent = onDeleteEvent,
                                    onExportToCalendar = { addEventToDeviceCalendar(context, it) }
                                )
                            }
                        } else if (selectedShiftFilter == DayShift.AFTERNOON) {
                            item {
                                Text(
                                    text = "Nenhum compromisso agendado para o turno da tarde.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)
                                )
                            }
                        }
                    }

                    // 🌙 TURNO DA NOITE
                    if (selectedShiftFilter == null || selectedShiftFilter == DayShift.NIGHT) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DayShift.NIGHT.tintColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, DayShift.NIGHT.tintColor.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("🌙", fontSize = 20.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "Turno da Noite",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "18:00 às 04:59",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = DayShift.NIGHT.tintColor.copy(alpha = 0.25f)
                                    ) {
                                        Text(
                                            text = if (nightEvents.isEmpty()) "Sem eventos" else "${nightEvents.size} evento(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = DayShift.NIGHT.tintColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (nightEvents.isNotEmpty()) {
                            items(nightEvents) { event ->
                                FamilyCalendarEventCard(
                                    event = event,
                                    onToggleCompleted = onToggleCompleted,
                                    onToggleReminder = onToggleReminder,
                                    onTriggerTestReminder = onTriggerTestReminder,
                                    onDeleteEvent = onDeleteEvent,
                                    onExportToCalendar = { addEventToDeviceCalendar(context, it) }
                                )
                            }
                        } else if (selectedShiftFilter == DayShift.NIGHT) {
                            item {
                                Text(
                                    text = "Nenhum compromisso agendado para o turno da noite.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // TAB 2: VISÃO RESUMIDA DA SEMANA
            else if (selectedTab == AgendaViewTab.WEEK) {
                item {
                    val weekStartFormat = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
                    val weekEndFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
                    val weekRangeText = remember(weekDates) {
                        "${weekStartFormat.format(weekDates.first().time)} até ${weekEndFormat.format(weekDates.last().time)}"
                    }

                    // Week Navigation Header
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { weekOffset -= 1 },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ChevronLeft, contentDescription = "Semana Anterior")
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (weekOffset == 0) "📆 Semana Atual" else "Semana de Compromissos",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (weekOffset != 0) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.clickable {
                                                    weekOffset = 0
                                                    selectedWeekDayIndex = null
                                                }
                                            ) {
                                                Text(
                                                    text = "Esta Semana",
                                                    fontSize = 10.sp,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = weekRangeText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                IconButton(
                                    onClick = { weekOffset += 1 },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ChevronRight, contentDescription = "Próxima Semana")
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // 7-DAY WEEK STRIP
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val shortDays = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
                                weekDates.forEachIndexed { index, dayCal ->
                                    val isDayToday = isToday(dayCal)
                                    val isDaySelected = selectedWeekDayIndex == index
                                    val dayEventsCount = state.calendarEvents.count { isEventOnCalendarDay(it, dayCal) }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isDaySelected) MaterialTheme.colorScheme.primary
                                                else if (isDayToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                                else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                            )
                                            .border(
                                                width = if (isDayToday) 1.5.dp else 0.5.dp,
                                                color = if (isDaySelected) MaterialTheme.colorScheme.primary
                                                else if (isDayToday) MaterialTheme.colorScheme.primary
                                                else Color.LightGray.copy(alpha = 0.4f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                selectedWeekDayIndex = if (selectedWeekDayIndex == index) null else index
                                            }
                                            .padding(vertical = 8.dp, horizontal = 2.dp)
                                    ) {
                                        Text(
                                            text = shortDays[index],
                                            fontSize = 11.sp,
                                            fontWeight = if (isDayToday || isDaySelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isDaySelected) Color.White else if (isDayToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = dayCal.get(Calendar.DAY_OF_MONTH).toString(),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDaySelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        if (dayEventsCount > 0) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isDaySelected) Color.White else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = dayEventsCount.toString(),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDaySelected) MaterialTheme.colorScheme.primary else Color.White
                                                    )
                                                }
                                            }
                                        } else {
                                            Box(modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedWeekDayIndex != null) "Toque no dia selecionado para ver toda a semana" else "Toque em qualquer dia para filtrar",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (selectedWeekDayIndex != null) {
                                    TextButton(
                                        onClick = { selectedWeekDayIndex = null },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Ver Semana Toda", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Shift Filter Chips for the Week
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedWeekShiftFilter == null,
                                    onClick = { selectedWeekShiftFilter = null },
                                    label = { Text("Todos os Turnos", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                )
                                FilterChip(
                                    selected = selectedWeekShiftFilter == DayShift.MORNING,
                                    onClick = { selectedWeekShiftFilter = if (selectedWeekShiftFilter == DayShift.MORNING) null else DayShift.MORNING },
                                    label = { Text("🌅 Manhã", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = selectedWeekShiftFilter == DayShift.AFTERNOON,
                                    onClick = { selectedWeekShiftFilter = if (selectedWeekShiftFilter == DayShift.AFTERNOON) null else DayShift.AFTERNOON },
                                    label = { Text("☀️ Tarde", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = selectedWeekShiftFilter == DayShift.NIGHT,
                                    onClick = { selectedWeekShiftFilter = if (selectedWeekShiftFilter == DayShift.NIGHT) null else DayShift.NIGHT },
                                    label = { Text("🌙 Noite", fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }

                // If specific day selected in week strip:
                if (selectedWeekDayIndex != null) {
                    val selCal = weekDates[selectedWeekDayIndex!!]
                    val dayName = fullDayFormat.format(selCal.time).replaceFirstChar { it.uppercase() }
                    val eventsForDay = state.calendarEvents
                        .filter { isEventOnCalendarDay(it, selCal) && (selectedWeekShiftFilter == null || getEventShift(it.timeString) == selectedWeekShiftFilter) }
                        .sortedBy { it.timeString }

                    item {
                        Text(
                            text = "Compromissos de $dayName (${eventsForDay.size}):",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (eventsForDay.isEmpty()) {
                        item {
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Nenhum evento neste dia da semana.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                                }
                            }
                        }
                    } else {
                        items(eventsForDay) { event ->
                            FamilyCalendarEventCard(
                                event = event,
                                onToggleCompleted = onToggleCompleted,
                                onToggleReminder = onToggleReminder,
                                onTriggerTestReminder = onTriggerTestReminder,
                                onDeleteEvent = onDeleteEvent,
                                onExportToCalendar = { addEventToDeviceCalendar(context, it) }
                            )
                        }
                    }
                } else {
                    // Grouped by days of the week that have events
                    val dayNames = listOf("Segunda-feira", "Terça-feira", "Quarta-feira", "Quinta-feira", "Sexta-feira", "Sábado", "Domingo")
                    val dayDateFormat = SimpleDateFormat("dd/MM", Locale.getDefault())
                    var totalWeekEvents = 0

                    weekDates.forEachIndexed { idx, dayCal ->
                        val dayEvents = state.calendarEvents
                            .filter { isEventOnCalendarDay(it, dayCal) && (selectedWeekShiftFilter == null || getEventShift(it.timeString) == selectedWeekShiftFilter) }
                            .sortedBy { it.timeString }
                        if (dayEvents.isNotEmpty()) {
                            totalWeekEvents += dayEvents.size
                            item {
                                val isDayToday = isToday(dayCal)
                                val formattedDate = dayDateFormat.format(dayCal.time)

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isDayToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "📅 ${dayNames[idx]} ($formattedDate)",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isDayToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isDayToday) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.primary
                                                ) {
                                                    Text(
                                                        text = "HOJE",
                                                        fontSize = 9.sp,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${dayEvents.size} ${if (dayEvents.size == 1) "atividade" else "atividades"}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            items(dayEvents) { event ->
                                FamilyCalendarEventCard(
                                    event = event,
                                    onToggleCompleted = onToggleCompleted,
                                    onToggleReminder = onToggleReminder,
                                    onTriggerTestReminder = onTriggerTestReminder,
                                    onDeleteEvent = onDeleteEvent,
                                    onExportToCalendar = { addEventToDeviceCalendar(context, it) }
                                )
                            }
                        }
                    }

                    if (totalWeekEvents == 0) {
                        item {
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("📅", fontSize = 42.sp)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Nenhum compromisso nesta semana",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Toque em '+' para cadastrar novas rotinas semanais para a família.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(onClick = onOpenAddEvent) {
                                        Text("Novo Compromisso")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 3: VISÃO COMPLETA (TODOS COM FILTROS)
            else if (selectedTab == AgendaViewTab.ALL) {
                item {
                    // Agenda Overview & Share Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "📅 Agenda Familiar Compartilhada",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Compromissos pontuais e rotinas recorrentes sincronizados com o grupo ${state.familyGroup.name}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Share Agenda Action Button
                            Button(
                                onClick = {
                                    shareCompleteAgenda(context, state.familyGroup.name, state.calendarEvents)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_agenda_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Compartilhar Agenda do Grupo (WhatsApp/Email)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Category & Recurrence Filter Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == "TODOS",
                            onClick = { selectedFilter = "TODOS" },
                            label = { Text("Todos (${state.calendarEvents.size})") }
                        )
                        FilterChip(
                            selected = selectedFilter == "RECORRENTES",
                            onClick = { selectedFilter = "RECORRENTES" },
                            label = { Text("🔁 Recorrentes (${state.calendarEvents.count { it.isRecurring }})") }
                        )
                        FilterChip(
                            selected = selectedFilter == "PONTUAIS",
                            onClick = { selectedFilter = "PONTUAIS" },
                            label = { Text("📅 Pontuais (${state.calendarEvents.count { !it.isRecurring }})") }
                        )
                        FilterChip(
                            selected = selectedFilter == "Escola",
                            onClick = { selectedFilter = "Escola" },
                            label = { Text("Escola") }
                        )
                        FilterChip(
                            selected = selectedFilter == "Saúde",
                            onClick = { selectedFilter = "Saúde" },
                            label = { Text("Saúde") }
                        )
                        FilterChip(
                            selected = selectedFilter == "Esporte",
                            onClick = { selectedFilter = "Esporte" },
                            label = { Text("Esporte") }
                        )
                        FilterChip(
                            selected = selectedFilter == "Lazer",
                            onClick = { selectedFilter = "Lazer" },
                            label = { Text("Lazer") }
                        )
                        FilterChip(
                            selected = selectedFilter == "Rotina",
                            onClick = { selectedFilter = "Rotina" },
                            label = { Text("Rotina") }
                        )
                    }
                }

                if (filteredAllEvents.isEmpty()) {
                    item {
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Nenhum compromisso nesta categoria",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Toque em '+' para agendar caronas, médicos ou tarefas escolares.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(onClick = onOpenAddEvent) {
                                    Text("Novo Compromisso")
                                }
                            }
                        }
                    }
                } else {
                    items(filteredAllEvents) { event ->
                        FamilyCalendarEventCard(
                            event = event,
                            onToggleCompleted = onToggleCompleted,
                            onToggleReminder = onToggleReminder,
                            onTriggerTestReminder = onTriggerTestReminder,
                            onDeleteEvent = onDeleteEvent,
                            onExportToCalendar = { addEventToDeviceCalendar(context, it) }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}

/**
 * Cartão de Compromisso da Agenda reutilizável nas 3 abas (Hoje, Semana, Todos)
 */
@Composable
fun FamilyCalendarEventCard(
    event: FamilyCalendarEvent,
    onToggleCompleted: (String, Boolean) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onTriggerTestReminder: (FamilyCalendarEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onExportToCalendar: (FamilyCalendarEvent) -> Unit
) {
    val categoryColor = when (event.category) {
        "Escola" -> Color(0xFF0284C7)
        "Saúde" -> Color(0xFFEF4444)
        "Esporte" -> Color(0xFFF59E0B)
        "Lazer" -> Color(0xFF10B981)
        else -> Color(0xFF8B5CF6)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_event_${event.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (event.isCompleted) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (event.isCompleted) 1.dp else 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = event.isCompleted,
                        onCheckedChange = { onToggleCompleted(event.id, it) },
                        modifier = Modifier.testTag("checkbox_${event.id}")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (event.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (event.isCompleted) Color.Gray else MaterialTheme.colorScheme.onSurface
                        )
                        val timeFormatted = if (!event.endTimeString.isNullOrBlank()) {
                            "⏰ ${event.timeString} às ${event.endTimeString}"
                        } else {
                            "⏰ ${event.timeString}"
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = categoryColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = event.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = categoryColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            val eventShift = remember(event.timeString) { getEventShift(event.timeString) }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = eventShift.tintColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "${eventShift.icon} ${eventShift.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = eventShift.tintColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Text(
                                text = timeFormatted,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (event.isRecurring) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Repeat,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = event.recurrenceFormattedText.replace("🔁 ", ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { onDeleteEvent(event.id) },
                    modifier = Modifier.testTag("delete_event_${event.id}")
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Excluir",
                        tint = Color.Gray.copy(alpha = 0.6f)
                    )
                }
            }

            if (event.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Participants & Location details
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val participantsText = remember(event.invitedMemberNames, event.assignedMemberName) {
                        if (event.invitedMemberNames.isNotEmpty()) {
                            event.invitedMemberNames.joinToString(", ")
                        } else {
                            event.assignedMemberName ?: "Toda a Família"
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            Icons.Default.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Participantes: $participantsText",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (event.locationName != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = event.locationName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Push Notification Reminder Setting Row
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (event.reminderEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val participantsList = remember(event.invitedMemberNames, event.assignedMemberName) {
                        if (event.invitedMemberNames.isNotEmpty()) event.invitedMemberNames.joinToString(", ")
                        else event.assignedMemberName ?: "participantes"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (event.reminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = if (event.reminderEnabled) MaterialTheme.colorScheme.primary else Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = if (event.reminderEnabled) "🔔 Alerta Ativo (${event.reminderMinutesBefore}m antes)" else "🔕 Alerta Desativado na Agenda",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (event.reminderEnabled) FontWeight.Bold else FontWeight.Normal,
                                color = if (event.reminderEnabled) MaterialTheme.colorScheme.primary else Color.Gray
                            )
                            Text(
                                text = if (event.reminderEnabled) "Notificará no celular de: $participantsList" else "Nenhum participante receberá alarme (apenas na agenda)",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = event.reminderEnabled,
                        onCheckedChange = { onToggleReminder(event.id, it) },
                        modifier = Modifier.testTag("switch_reminder_${event.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action buttons: Test Push Alert & Export to Calendar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onTriggerTestReminder(event) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_push_button_${event.id}")
                ) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Testar Alerta", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }

                OutlinedButton(
                    onClick = { onExportToCalendar(event) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Exportar", fontSize = 11.sp)
                }
            }
        }
    }
}

/**
 * Verifica se um evento agendado ou recorrente deve ocorrer no dia indicado pelo Calendar
 */
fun isEventOnCalendarDay(event: FamilyCalendarEvent, targetCal: Calendar): Boolean {
    val targetDayOfWeek = targetCal.get(Calendar.DAY_OF_WEEK) // 1=Dom, 2=Seg, ... 7=Sáb
    val targetDayOfMonth = targetCal.get(Calendar.DAY_OF_MONTH)
    val targetMonth = targetCal.get(Calendar.MONTH)
    val targetYear = targetCal.get(Calendar.YEAR)

    val eventCal = Calendar.getInstance().apply { timeInMillis = event.dateMillis }
    val eventDayOfMonth = eventCal.get(Calendar.DAY_OF_MONTH)
    val eventMonth = eventCal.get(Calendar.MONTH)
    val eventYear = eventCal.get(Calendar.YEAR)

    return when (event.recurrenceType) {
        EventRecurrenceType.NONE -> {
            targetDayOfMonth == eventDayOfMonth && targetMonth == eventMonth && targetYear == eventYear
        }
        EventRecurrenceType.DAILY -> true
        EventRecurrenceType.WORKDAYS -> {
            targetDayOfWeek in Calendar.MONDAY..Calendar.FRIDAY
        }
        EventRecurrenceType.WEEKLY -> {
            if (event.recurrenceDaysOfWeek.isNotEmpty()) {
                event.recurrenceDaysOfWeek.contains(targetDayOfWeek)
            } else {
                eventCal.get(Calendar.DAY_OF_WEEK) == targetDayOfWeek
            }
        }
        EventRecurrenceType.MONTHLY -> {
            targetDayOfMonth == eventDayOfMonth
        }
    }
}

/**
 * Retorna os 7 dias da semana (de Segunda a Domingo) para o offset de semana fornecido
 */
fun getWeekDates(weekOffset: Int): List<Calendar> {
    val cal = Calendar.getInstance().apply {
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        add(Calendar.WEEK_OF_YEAR, weekOffset)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return (0..6).map { dayIndex ->
        (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, dayIndex)
        }
    }
}

/**
 * Verifica se a data do Calendar é o dia de hoje
 */
fun isToday(cal: Calendar): Boolean {
    val today = Calendar.getInstance()
    return cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
           cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
}

// Function to export / share complete agenda via WhatsApp or native share sheet
private fun shareCompleteAgenda(
    context: Context,
    groupName: String,
    events: List<FamilyCalendarEvent>
) {
    val sb = StringBuilder()
    sb.append("📅 *Agenda Familiar Compartilhada - $groupName*\n\n")

    if (events.isEmpty()) {
        sb.append("Nenhum compromisso pendente no momento.\n")
    } else {
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        events.forEach { evt ->
            val status = if (evt.isCompleted) "✅ [Concluído]" else "⏳ [Pendente]"
            val timeText = if (!evt.endTimeString.isNullOrBlank()) "${evt.timeString} às ${evt.endTimeString}" else evt.timeString
            sb.append("$status *${evt.title}*\n")
            if (evt.isRecurring) {
                sb.append("${evt.recurrenceFormattedText}\n")
            }
            sb.append("⏰ Horário: $timeText | Categoria: ${evt.category}\n")
            if (!evt.assignedMemberName.isNullOrBlank()) {
                sb.append("👤 Responsável: ${evt.assignedMemberName}\n")
            }
            if (!evt.locationName.isNullOrBlank()) {
                sb.append("📍 Local: ${evt.locationName}\n")
            }
            if (evt.description.isNotBlank()) {
                sb.append("📝 Obs: ${evt.description}\n")
            }
            sb.append("─────────────────────\n")
        }
    }
    sb.append("\nSincronizado via Família Segura App 🛡️")

    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, sb.toString())
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Compartilhar Agenda Familiar")
    context.startActivity(shareIntent)
}

// Function to add event into device system calendar
private fun addEventToDeviceCalendar(context: Context, event: FamilyCalendarEvent) {
    try {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, event.title)
            val desc = buildString {
                if (event.description.isNotBlank()) append("${event.description}\n")
                if (event.isRecurring) append("Frequência: ${event.recurrenceFormattedText}\n")
                append("Responsável: ${event.assignedMemberName ?: "Família"}")
            }
            putExtra(CalendarContract.Events.DESCRIPTION, desc)
            if (event.locationName != null) {
                putExtra(CalendarContract.Events.EVENT_LOCATION, event.locationName)
            }
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.dateMillis)

            // If recurring event, supply standard RFC 5545 RRULE
            if (event.isRecurring) {
                val rrule = when (event.recurrenceType) {
                    EventRecurrenceType.DAILY -> "FREQ=DAILY"
                    EventRecurrenceType.WORKDAYS -> "FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR"
                    EventRecurrenceType.MONTHLY -> "FREQ=MONTHLY"
                    EventRecurrenceType.WEEKLY -> {
                        val byDay = event.recurrenceDaysOfWeek.mapNotNull {
                            when (it) {
                                2 -> "MO"
                                3 -> "TU"
                                4 -> "WE"
                                5 -> "TH"
                                6 -> "FR"
                                7 -> "SA"
                                1 -> "SU"
                                else -> null
                            }
                        }.joinToString(",")
                        if (byDay.isNotEmpty()) "FREQ=WEEKLY;BYDAY=$byDay" else "FREQ=WEEKLY"
                    }
                    EventRecurrenceType.NONE -> null
                }
                if (rrule != null) {
                    putExtra(CalendarContract.Events.RRULE, rrule)
                }
            }
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        // Fallback share single event
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, "📅 Compromisso Familiar: ${event.title} às ${event.timeString} em ${event.locationName ?: "Família"}")
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(sendIntent, "Compartilhar Compromisso"))
    }
}
