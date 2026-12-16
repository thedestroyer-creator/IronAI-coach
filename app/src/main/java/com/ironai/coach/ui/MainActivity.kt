package com.ironai.coach.ui

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironai.coach.coach.AiProgressionEngine
import com.ironai.coach.coach.CoachStatus
import com.ironai.coach.data.AppState
import com.ironai.coach.data.WorkoutRepository
import com.ironai.coach.model.ExerciseDef
import com.ironai.coach.model.ExerciseSession
import com.ironai.coach.model.LoggedSet
import com.ironai.coach.model.ProgramCatalog
import com.ironai.coach.model.WeekType
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.roundToInt

private val BgDark = Color(0xFF090B10)
private val SurfaceDark = Color(0xFF121620)
private val Surface2Dark = Color(0xFF1A202E)
private val AccentBlue = Color(0xFF38BDF8)
private val GreenOk = Color(0xFF22C55E)
private val AmberDeload = Color(0xFFF59E0B)
private val RoseOver = Color(0xFFF43F5E)
private val TextLight = Color(0xFFF1F5F9)
private val MutedText = Color(0xFF94A3B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = WorkoutRepository(applicationContext)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BgDark,
                    surface = SurfaceDark,
                    primary = AccentBlue,
                    onBackground = TextLight,
                    onSurface = TextLight
                )
            ) {
                IronAiApp(repo)
            }
        }
    }
}

@Composable
fun IronAiApp(repo: WorkoutRepository) {
    var state by remember { mutableStateOf(repo.load()) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Train, 1 = 52-Wk Calendar, 2 = Progress
    var timerSec by remember { mutableIntStateOf(0) }
    var timerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(timerRunning, timerSec) {
        if (timerRunning && timerSec > 0) {
            delay(1000L)
            timerSec -= 1
            if (timerSec == 0) {
                timerRunning = false
                try {
                    ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
                        .startTone(ToneGenerator.TONE_PROP_BEEP, 250)
                } catch (_: Exception) {}
            }
        }
    }

    fun updateState(newState: AppState) {
        state = newState
        repo.save(newState)
    }

    val meta = ProgramCatalog.getWeekMeta(state.week, state.forceDeload, state.startDateIso)

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark) {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Train") },
                    icon = {}
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("52-Wk Cal") },
                    icon = {}
                )
                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    label = { Text("Progress") },
                    icon = {}
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("IronAI Coach", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text("${meta.quarter} • ${meta.dateRangeLabel}", fontSize = 12.sp, color = MutedText)
                }
                FilledTonalButton(onClick = { activeTab = 1 }) {
                    val tag = if (meta.type == WeekType.DELOAD) "DELOAD" else meta.type.name.take(5)
                    Text("Wk ${state.week} • $tag", fontWeight = FontWeight.Bold)
                }
            }

            when (activeTab) {
                0 -> {
                    Surface(
                        color = if (meta.type == WeekType.DELOAD) Color(0xFF2B2110) else SurfaceDark,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Week ${state.week} of 52", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                TextButton(onClick = { updateState(state.copy(forceDeload = !state.forceDeload)) }) {
                                    Text(if (state.forceDeload) "Deload: ON" else "Deload: OFF", color = AmberDeload)
                                }
                            }
                            Text(meta.description, fontSize = 12.sp, color = MutedText)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProgramCatalog.days.forEach { day ->
                            FilterChip(
                                selected = day.id == state.activeDayId,
                                onClick = { updateState(state.copy(activeDayId = day.id)) },
                                label = { Text(day.shortLabel, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }

                    Surface(
                        color = Surface2Dark,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val m = timerSec / 60
                            val s = timerSec % 60
                            Text(
                                text = "REST %02d:%02d".format(m, s),
                                fontWeight = FontWeight.ExtraBold,
                                color = AccentBlue,
                                fontSize = 14.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(60 to "1m", 90 to "90s", 120 to "2m", 180 to "3m").forEach { (sec, lbl) ->
                                    OutlinedButton(
                                        onClick = { timerSec = sec; timerRunning = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text(lbl, fontSize = 11.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { timerRunning = false; timerSec = 0 },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Stop", fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    val currentDay = ProgramCatalog.days.find { it.id == state.activeDayId } ?: ProgramCatalog.days.first()
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(currentDay.title, color = AccentBlue, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        items(currentDay.exercises, key = { it.id }) { ex ->
                            ExerciseCard(
                                rawEx = ex,
                                week = state.week,
                                forceDeload = state.forceDeload,
                                history = state.logs[ex.id].orEmpty(),
                                onLogSet = { w, r, rpe ->
                                    val list = state.logs[ex.id].orEmpty().toMutableList()
                                    val idx = list.indexOfFirst { it.week == state.week }
                                    val newSet = LoggedSet(w, r, rpe)
                                    if (idx >= 0) {
                                        val old = list[idx]
                                        list[idx] = old.copy(sets = old.sets + newSet)
                                    } else {
                                        list.add(ExerciseSession(state.week, LocalDate.now().toString(), listOf(newSet)))
                                    }
                                    val updatedLogs = state.logs.toMutableMap()
                                    updatedLogs[ex.id] = list
                                    updateState(state.copy(logs = updatedLogs))
                                    timerSec = ex.restSeconds
                                    timerRunning = true
                                },
                                onRemoveSet = { setIdx ->
                                    val list = state.logs[ex.id].orEmpty().toMutableList()
                                    val idx = list.indexOfFirst { it.week == state.week }
                                    if (idx >= 0) {
                                        val old = list[idx]
                                        val rem = old.sets.toMutableList().apply { removeAt(setIdx) }
                                        if (rem.isEmpty()) list.removeAt(idx) else list[idx] = old.copy(sets = rem)
                                        val updatedLogs = state.logs.toMutableMap()
                                        updatedLogs[ex.id] = list
                                        updateState(state.copy(logs = updatedLogs))
                                    }
                                }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
                1 -> Calendar52WeekTab(
                    state = state,
                    onSelectWeek = { wk ->
                        updateState(state.copy(week = wk))
                        activeTab = 0
                    }
                )
                else -> ProgressTab(state = state, repo = repo, onRestore = { updateState(it) })
            }
        }
    }
}

@Composable
fun Calendar52WeekTab(state: AppState, onSelectWeek: (Int) -> Unit) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("52-Week 1-Year Calendar", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            Text("Tap any week to jump to its workouts & phase targets.", fontSize = 12.sp, color = MutedText)
            Spacer(modifier = Modifier.height(4.dp))
        }
        items((1..52).toList()) { wk ->
            val meta = ProgramCatalog.getWeekMeta(wk, false, state.startDateIso)
            val daysDone = ProgramCatalog.days.count { day ->
                day.exercises.any { ex ->
                    state.logs[ex.id].orEmpty().any { it.week == wk && it.sets.isNotEmpty() }
                }
            }
            val isSelected = wk == state.week
            val badgeColor = when (meta.type) {
                WeekType.DELOAD -> AmberDeload
                WeekType.OVERREACH -> RoseOver
                WeekType.PEAK_TEST -> GreenOk
                WeekType.ACCUMULATION -> AccentBlue
            }

            Surface(
                color = if (isSelected) Color(0xFF172536) else SurfaceDark,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().clickable { onSelectWeek(wk) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Week $wk • ${meta.dateRangeLabel}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (isSelected) AccentBlue else Color.White
                        )
                        Text(meta.quarter, fontSize = 12.sp, color = MutedText)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            meta.type.name.replace("_", " "),
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "$daysDone/5 days",
                            color = if (daysDone == 5) GreenOk else MutedText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun ExerciseCard(
    rawEx: ExerciseDef,
    week: Int,
    forceDeload: Boolean,
    history: List<ExerciseSession>,
    onLogSet: (Double, Int, Double) -> Unit,
    onRemoveSet: (Int) -> Unit
) {
    val ex = ProgramCatalog.adaptForWeek(rawEx, week)
    val rec = AiProgressionEngine.recommend(rawEx, week, forceDeload, history)
    val todaySess = history.find { it.week == week }
    val loggedSets = todaySess?.sets.orEmpty()

    var weightText by remember(ex.id, week, rec.targetWeightKg) { mutableStateOf(rec.targetWeightKg.toString()) }
    var repsText by remember(ex.id, week, rec.targetReps) { mutableStateOf(rec.targetReps.toString()) }
    var rpeText by remember(ex.id, week, rec.targetRpe) { mutableStateOf(rec.targetRpe.toString()) }

    Surface(color = SurfaceDark, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(ex.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    Text("${ex.muscle} • ${rec.targetSets}x${ex.minReps}-${ex.maxReps} @ RPE ${rec.targetRpe}", fontSize = 12.sp, color = MutedText)
                }
                Text(
                    "${loggedSets.size}/${rec.targetSets}",
                    color = if (loggedSets.size >= rec.targetSets) GreenOk else AccentBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            val boxColor = when (rec.status) {
                CoachStatus.LEVEL_UP -> Color(0xFF102A1D)
                CoachStatus.DELOAD -> Color(0xFF2B2110)
                CoachStatus.NORMAL -> Surface2Dark
            }
            Surface(color = boxColor, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(9.dp)) {
                    Text("AI Target: ${rec.targetWeightKg} kg x ${rec.targetReps} reps", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(rec.reason, fontSize = 11.sp, color = MutedText)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("kg", fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { repsText = it },
                    label = { Text("Reps", fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = rpeText,
                    onValueChange = { rpeText = it },
                    label = { Text("RPE", fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                Button(
                    onClick = {
                        val w = weightText.toDoubleOrNull() ?: rec.targetWeightKg
                        val r = repsText.toIntOrNull() ?: rec.targetReps
                        val rpe = rpeText.toDoubleOrNull() ?: rec.targetRpe
                        onLogSet(w, r, rpe)
                    },
                    modifier = Modifier.height(54.dp)
                ) {
                    Text("+ Log", fontWeight = FontWeight.Bold)
                }
            }

            if (loggedSets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    loggedSets.forEachIndexed { idx, s ->
                        Surface(
                            color = Color(0xFF102A1D),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { onRemoveSet(idx) }
                        ) {
                            Text(
                                "S${idx + 1}: ${s.weightKg}kg x ${s.reps} @${s.rpe} ✕",
                                color = GreenOk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressTab(state: AppState, repo: WorkoutRepository, onRestore: (AppState) -> Unit) {
    val allSets = state.logs.values.flatten().flatMap { it.sets }
    val totalVolume = allSets.sumOf { it.weightKg * it.reps }.roundToInt()
    val clipboard = LocalClipboardManager.current
    var backupJson by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Total Logged Sets", fontSize = 12.sp, color = MutedText)
                    Text("${allSets.size}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Total Volume", fontSize = 12.sp, color = MutedText)
                    Text("$totalVolume kg", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Best Logged Weights (kg)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(8.dp))
                ProgramCatalog.days.flatMap { it.exercises }.filter { it.isCompound }.forEach { ex ->
                    val best = state.logs[ex.id].orEmpty().flatMap { it.sets }.maxOfOrNull { it.weightKg } ?: ex.baseWeightKg
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(ex.name, fontSize = 13.sp, color = MutedText)
                        Text("$best kg", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                    }
                }
            }
        }

        Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup & Restore (JSON)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "Export copies your 1-year logs to clipboard; paste JSON below to restore.",
                    fontSize = 12.sp,
                    color = MutedText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val json = repo.toJsonString(state)
                            backupJson = json
                            clipboard.setText(AnnotatedString(json))
                            statusMsg = "Exported & copied JSON to clipboard."
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Export JSON", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val imported = repo.fromJsonString(backupJson.trim())
                            if (imported != null) {
                                onRestore(imported)
                                statusMsg = "Backup restored successfully!"
                            } else {
                                statusMsg = "Invalid JSON format. Nothing changed."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Import JSON", fontWeight = FontWeight.Bold)
                    }
                }
                if (statusMsg.isNotEmpty()) {
                    Text(
                        statusMsg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (statusMsg.startsWith("Invalid")) RoseOver else GreenOk
                    )
                }
                OutlinedTextField(
                    value = backupJson,
                    onValueChange = { backupJson = it },
                    label = { Text("JSON Backup Data", fontSize = 11.sp) },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
