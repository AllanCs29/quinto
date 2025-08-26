package com.example.routineapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.routineapp.data.*
import com.example.routineapp.ui.theme.RoutineTheme
import com.example.routineapp.util.PdfExporter
import com.example.routineapp.util.ReminderScheduler
import com.example.routineapp.util.Notifier
import java.time.LocalDate
import java.time.DayOfWeek
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab { HOY, PESAS, FUTBOL, ESTUDIO, STATS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var dark by remember { mutableStateOf(getThemeDark(this)) }
            RoutineTheme(dark = dark) {
                val ctx = this
                var tab by remember { mutableStateOf(Tab.HOY) }
                var items by remember { mutableStateOf(loadItems(ctx)) }
                var ex by remember { mutableStateOf(loadExercises(ctx)) }

                Scaffold(topBar = {
                    TopAppBar(title = {
                        Column {
                            Text("RoutineApp", fontWeight = FontWeight.Bold)
                            Text(LocalDate.now().toString(), style = MaterialTheme.typography.labelSmall)
                        }
                    }, actions = {
                        TextButton(onClick = {
                            val ok = PdfExporter.exportToday(ctx, items)
                            val msg = if (ok) "PDF exportado a Descargas" else "Error al exportar PDF"
                            Notifier.notify(ctx, "Exportar", msg, 100)
                        }) { Text("Exportar PDF") }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = {
                            dark = !dark; setThemeDark(ctx, dark)
                        }) { Text(if (dark) "Claro" else "Oscuro") }
                    })
                }) { inner ->
                    Column(Modifier.padding(inner).padding(12.dp)) {
                        TabRow(selectedTabIndex = tab.ordinal) {
                            Tab.values().forEachIndexed { i, t ->
                                Tab(selected = tab.ordinal==i, onClick={ tab = t }, text={ Text(t.name) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))

                        when (tab) {
                            Tab.HOY -> TodayTab(items,
                                onToggle = { idx, checked ->
                                    items = items.toMutableList().also { list ->
                                        list[idx] = list[idx].copy(done = checked)
                                    }
                                },
                                onAdd = { title, time ->
                                    items = items + RoutineItem(title, time, false)
                                },
                                onGenerate = { items = generateTodayPlan() },
                                onSave = {
                                    saveItems(ctx, items)
                                    ReminderScheduler.scheduleToday(ctx)
                                    val done = items.count { it.done }
                                    appendHistory(ctx, done, items.size)
                                }
                            )
                            Tab.PESAS -> WeightsTab(exList = ex.ifEmpty { defaultWeightsPlan() },
                                onUpdate = { ex = it; saveExercises(ctx, it) })
                            Tab.FUTBOL -> FootballTab()
                            Tab.ESTUDIO -> StudyTabWithPomodoro()
                            Tab.STATS -> StatsTab(history = loadHistory(ctx))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TodayTab(
    items: List<RoutineItem>,
    onToggle: (Int, Boolean) -> Unit,
    onAdd: (String, String?) -> Unit,
    onGenerate: () -> Unit,
    onSave: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(title, { title = it }, label={ Text("Actividad") }, modifier=Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(time, { time = it }, label={ Text("Hora HH:mm") }, modifier=Modifier.width(140.dp))
    }
    Spacer(Modifier.height(8.dp))
    Row {
        Button(onClick = { if (title.isNotBlank()) { onAdd(title.trim(), time.ifBlank { null }); title=""; time="" } }) { Text("Agregar") }
        Spacer(Modifier.width(8.dp))
        Button(onClick = onGenerate) { Text("Generar plan de HOY") }
        Spacer(Modifier.width(8.dp))
        Button(onClick = onSave) { Text("Guardar + Notificar") }
    }
    Spacer(Modifier.height(12.dp))

    val done = items.count { it.done }
    Text("Progreso: $done/${items.size}", fontWeight = FontWeight.Bold)

    LazyColumn {
        itemsIndexed(items) { idx, it ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).border(1.dp, Color(0x33000000)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(it.time ?: "—", modifier=Modifier.width(64.dp))
                Spacer(Modifier.width(8.dp))
                Checkbox(checked = it.done, onCheckedChange = { c -> onToggle(idx, c) })
                Spacer(Modifier.width(8.dp))
                Text(it.title)
            }
        }
    }
}

fun generateTodayPlan(): List<RoutineItem> {
    val dow = LocalDate.now().dayOfWeek
    val list = mutableListOf<RoutineItem>()
    list += RoutineItem("Levantarse", "07:00")
    list += RoutineItem("Trabajo", "08:00")
    val pesas = when (dow) {
        DayOfWeek.MONDAY -> "Pesas: Empuje (Pecho/Hombro/Tríceps)"
        DayOfWeek.TUESDAY -> "Pesas: Piernas (Cuádriceps/Glúteo)"
        DayOfWeek.WEDNESDAY -> "Pesas: Tirón (Espalda/Bíceps)"
        DayOfWeek.THURSDAY -> "Pesas: Full Body ligero"
        DayOfWeek.FRIDAY -> "Pesas: Core + movilidad"
        else -> null
    }
    pesas?.let { list += RoutineItem(it, "16:00") }
    list += RoutineItem("Estudio programación (2h)", "17:15")
    list += RoutineItem("Fútbol: rondos/decisiones 20-30m", "21:00")
    list += RoutineItem("Higiene / Ordenar cuarto", "22:00")
    return list
}

@Composable
fun WeightsTab(exList: List<Exercise>, onUpdate: (List<Exercise>) -> Unit) {
    Text("Rutina del día (mancuernas/barra corta)", fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    LazyColumn {
        itemsIndexed(exList) { idx, e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).border(1.dp, Color(0x33000000)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, fontWeight = FontWeight.SemiBold)
                    Text("${e.sets} x ${e.reps} reps")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${e.doneSets}/${e.sets}")
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val up = exList.toMutableList()
                        val cur = e.doneSets + 1
                        up[idx] = e.copy(doneSets = cur.coerceAtMost(e.sets))
                        onUpdate(up)
                    }) { Text("+ set") }
                }
            }
        }
    }
}

fun defaultWeightsPlan(): List<Exercise> {
    val dow = LocalDate.now().dayOfWeek
    return when (dow) {
        DayOfWeek.MONDAY -> listOf(
            Exercise("Press banca con mancuernas", 4, 8),
            Exercise("Elevaciones laterales", 3, 12),
            Exercise("Fondos en banco", 3, 12),
            Exercise("Flexiones", 3, 15),
        )
        DayOfWeek.TUESDAY -> listOf(
            Exercise("Sentadilla goblet", 4, 10),
            Exercise("Zancadas con mancuernas", 3, 12),
            Exercise("Puente de glúteo", 3, 15),
        )
        DayOfWeek.WEDNESDAY -> listOf(
            Exercise("Remo con mancuerna", 4, 10),
            Exercise("Curl bíceps alterno", 3, 12),
            Exercise("Face pulls con banda", 3, 15),
        )
        DayOfWeek.THURSDAY -> listOf(
            Exercise("Peso muerto rumano", 4, 8),
            Exercise("Press militar", 3, 10),
            Exercise("Plancha", 3, 45),
        )
        DayOfWeek.FRIDAY -> listOf(
            Exercise("Rueda abdominal / Hollow", 4, 12),
            Exercise("Farmer walk (pasos)", 4, 40),
            Exercise("Hip hinge movilidad", 3, 10),
        )
        else -> listOf(
            Exercise("Circuito movilidad", 3, 10),
        )
    }
}

@Composable
fun FootballTab() {
    Text("Fútbol — Mejora de toma de decisiones", fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    val drills = listOf(
        "Rondos 4v2: máxima velocidad + orientación corporal (2x6')",
        "1v1 cierre de espacios: temporización (2x5')",
        "Juego posicional 3 zonas: cuándo saltar vs temporizar (2x8')",
        "Primer control orientado + pase (3x8)"
    )
    drills.forEach {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp).border(1.dp, Color(0x33000000)).padding(8.dp)) {
            Text(it)
        }
    }
}

@Composable
fun StudyTabWithPomodoro() {
    Text("Estudio — Pomodoro", fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    var work by remember { mutableStateOf(50) }  // minutes
    var rest by remember { mutableStateOf(10) }
    var remaining by remember { mutableStateOf(0) } // seconds
    var running by remember { mutableStateOf(false) }
    var onWork by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }

    fun start() {
        if (running) return
        running = true
        val startSec = (if (onWork) work else rest) * 60
        remaining = if (remaining>0) remaining else startSec
        job = scope.launch {
            while (remaining > 0 && running) {
                delay(1000)
                remaining -= 1
            }
            if (remaining <= 0) {
                running = false
                onWork = !onWork
                remaining = 0
                com.example.routineapp.util.Notifier.notify(
                    androidx.compose.ui.platform.LocalContext.current,
                    if (onWork) "Descanso terminado" else "Bloque terminado",
                    if (onWork) "¡A estudiar!" else "Toma un descanso",
                    200
                )
            }
        }
    }
    fun pause() { running = false; job?.cancel() }
    fun reset() { running = false; job?.cancel(); remaining = 0; onWork = true }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Trabajo (min)")
        Spacer(Modifier.width(6.dp))
        OutlinedTextField(work.toString(), { v -> v.toIntOrNull()?.let { work = it.coerceIn(5,120) } },
            modifier = Modifier.width(90.dp))
        Spacer(Modifier.width(12.dp))
        Text("Descanso (min)")
        Spacer(Modifier.width(6.dp))
        OutlinedTextField(rest.toString(), { v -> v.toIntOrNull()?.let { rest = it.coerceIn(1,60) } },
            modifier = Modifier.width(90.dp))
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = { start() }) { Text(if (running) "Continuar" else "Iniciar") }
        Spacer(Modifier.width(8.dp))
        Button(onClick = { pause() }) { Text("Pausar") }
        Spacer(Modifier.width(8.dp))
        Button(onClick = { reset() }) { Text("Reset") }
        Spacer(Modifier.width(12.dp))
        val mins = remaining / 60
        val secs = remaining % 60
        Text("Tiempo: %02d:%02d".format(mins, secs), fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StatsTab(history: List<DayHistory>) {
    val last = history.takeLast(7)
    if (last.isEmpty()) {
        Text("Sin datos aún. Guarda tu día para empezar a ver progreso.")
        return
    }
    Text("Progreso de los últimos días", fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    // Simple bar chart
    val maxTotal = last.maxOf { it.total.coerceAtLeast(1) }
    Canvas(Modifier.fillMaxWidth().height(160.dp).border(1.dp, Color(0x33000000)).padding(8.dp)) {
        val barW = size.width / (last.size * 2)
        last.forEachIndexed { i, d ->
            val pct = if (d.total==0) 0f else d.done.toFloat()/d.total.toFloat()
            val h = size.height * pct
            val x = (i * 2 + 1) * barW
            drawRect(
                color = Color(0xFF6B7D57), // olive
                topLeft = androidx.compose.ui.geometry.Offset(x, size.height - h),
                size = androidx.compose.ui.geometry.Size(barW, h)
            )
        }
    }
}
