package com.jefzarab.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var narrator: Narrator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        narrator = Narrator(this)
        val levels = loadLevels(this)
        setContent { App(levels, narrator) }
    }

    override fun onDestroy() {
        super.onDestroy()
        narrator.shutdown()
    }
}

@Composable
fun App(levels: List<Level>, narrator: Narrator) {
    var book by remember { mutableStateOf<Book?>(null) }
    var lesson by remember { mutableStateOf<Lesson?>(null) }
    BackHandler(enabled = book != null) {
        if (lesson != null) lesson = null else book = null
    }
    MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondary = Color(0xFF8D6E00))) {
        Surface(Modifier.fillMaxSize()) {
            val l = lesson
            val b = book
            when {
                l != null -> LessonScreen(l, narrator) { lesson = null }
                b != null -> BookScreen(b, { book = null }) { lesson = it }
                else -> Home(levels) { book = it }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Home(levels: List<Level>, onBook: (Book) -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("JefzArab") }) }) { p ->
        LazyColumn(
            Modifier.padding(p).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            levels.forEach { lv ->
                item {
                    Text(
                        lv.title, style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                }
                items(lv.books) { b ->
                    Card(onClick = { onBook(b) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(b.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${b.subtitle} • " +
                                    if (b.lessons.isEmpty()) "segera hadir" else "${b.lessons.size} pelajaran",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookScreen(book: Book, onBack: () -> Unit, onLesson: (Lesson) -> Unit) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(book.title) },
            navigationIcon = { TextButton(onClick = onBack) { Text("‹ Kembali") } }
        )
    }) { p ->
        if (book.lessons.isEmpty()) {
            Box(Modifier.padding(p).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Isi kitab ini sedang disiapkan.", modifier = Modifier.padding(24.dp))
            }
        } else {
            LazyColumn(
                Modifier.padding(p).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }
                items(book.lessons) { l ->
                    Card(onClick = { onLesson(l) }, modifier = Modifier.fillMaxWidth()) {
                        Text(l.title, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(lesson: Lesson, narrator: Narrator, onBack: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(lesson.title, maxLines = 1) },
            navigationIcon = { TextButton(onClick = onBack) { Text("‹ Kembali") } }
        )
    }) { p ->
        Column(Modifier.padding(p)) {
            TabRow(selectedTabIndex = tab) {
                listOf("Mode Normal", "Mode Animasi").forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                }
            }
            if (tab == 0) NormalMode(lesson) else AnimMode(lesson, narrator)
        }
    }
}

/** Mode Normal: halaman buku, semua langsung tampil. */
@Composable
fun NormalMode(lesson: Lesson) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { Spacer(Modifier.height(12.dp)) }
        itemsIndexed(lesson.steps) { _, s ->
            StepBlocks(s, s.text, 99, 99)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE0E0E0)))
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun stepSec(s: Step): Float =
    1.5f + s.ar.length * 0.09f + s.text.length * 0.07f +
        (s.dalil?.ar?.length ?: 0) * 0.09f + s.note.length * 0.07f

private fun fmt(sec: Float): String {
    val s = sec.toInt()
    return "%d:%02d".format(s / 60, s % 60)
}

/** Mode Animasi: guru mengajar. Suara, teks isi buku, bagan, dan tabel muncul berurutan. */
@Composable
fun AnimMode(lesson: Lesson, narrator: Narrator) {
    val steps = lesson.steps
    if (steps.isEmpty()) return

    var idx by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var ended by remember { mutableStateOf(false) }
    var shown by remember { mutableIntStateOf(0) }
    var stage by remember { mutableIntStateOf(99) }
    var reveal by remember { mutableIntStateOf(99) }
    var speed by remember { mutableFloatStateOf(1f) }
    var restart by remember { mutableIntStateOf(0) }
    var seeking by remember { mutableStateOf(false) }
    var seekPos by remember { mutableFloatStateOf(0f) }
    val step = steps[idx]

    DisposableEffect(Unit) { onDispose { narrator.stop() } }

    LaunchedEffect(idx, playing, restart) {
        if (!playing) {
            narrator.stop(); stage = 99; reveal = 99
            return@LaunchedEffect
        }
        val sp = speed
        shown = 0; reveal = 0; stage = 1
        if (step.ar.isNotBlank()) {
            if (!narrator.say(step.ar, true, sp)) delay((1500 / sp).toLong())
        }
        stage = 2
        coroutineScope {
            val depth = step.tree?.depth() ?: 0
            val grow = launch {
                for (i in 0..depth) { reveal = i; delay((900 / sp).toLong()) }
                reveal = 99
            }
            val typer = launch {
                while (shown < step.text.length) { delay((60 / sp).toLong()); shown++ }
            }
            val spoke = narrator.speakMixed(step.text, sp)
            if (spoke) typer.cancel() else typer.join()
            grow.join()
        }
        shown = step.text.length
        step.dalil?.let {
            stage = 3
            if (!narrator.say(it.ar.replace("•", " "), true, sp)) delay((1800 / sp).toLong())
        }
        if (step.note.isNotBlank()) {
            stage = 4
            if (!narrator.speakMixed(step.note, sp)) delay((1500 / sp).toLong())
        }
        stage = 99
        delay(700)
        if (idx < steps.lastIndex) idx++ else { playing = false; ended = true }
    }

    val text = if (playing) step.text.take(shown) else step.text
    val shownIdx = if (seeking) seekPos.roundToInt() else idx
    val total = steps.map { stepSec(it) }.sum() / speed
    val elapsed = steps.take(shownIdx).map { stepSec(it) }.sum() / speed

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (narrator.checked && (!narrator.idOk || !narrator.arOk)) {
            Text(
                "Suara " + listOfNotNull(
                    if (!narrator.idOk) "Indonesia" else null,
                    if (!narrator.arOk) "Arab" else null
                ).joinToString(" & ") +
                    " belum terpasang. Pasang di Pengaturan > Text-to-speech. Teks tetap berjalan tanpa suara.",
                style = MaterialTheme.typography.bodySmall, color = Color(0xFFB71C1C),
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(8.dp))
            StepBlocks(step, text, stage, reveal, 17.sp)
            Spacer(Modifier.height(16.dp))
        }

        // slider waktu / posisi pelajaran
        if (steps.size > 1) {
            Slider(
                value = if (seeking) seekPos else idx.toFloat(),
                onValueChange = { seeking = true; seekPos = it },
                onValueChangeFinished = {
                    idx = seekPos.roundToInt().coerceIn(0, steps.lastIndex)
                    ended = false; seeking = false
                },
                valueRange = 0f..steps.lastIndex.toFloat(),
                steps = steps.size - 2
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("≈ " + fmt(elapsed), style = MaterialTheme.typography.labelSmall)
            Text("Langkah ${shownIdx + 1} dari ${steps.size}", style = MaterialTheme.typography.labelMedium)
            Text("≈ " + fmt(total), style = MaterialTheme.typography.labelSmall)
        }

        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(enabled = idx > 0, onClick = { ended = false; idx-- }) { Text("‹ Sebelumnya") }
            Button(onClick = {
                if (!playing && ended) { idx = 0; ended = false }
                playing = !playing
            }) { Text(if (playing) "Jeda" else "Putar") }
            OutlinedButton(enabled = idx < steps.lastIndex, onClick = { idx++ }) { Text("Lanjut ›") }
        }

        // slider kecepatan suara
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Kecepatan ${"%.1f".format(speed)}x", style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.width(110.dp))
            Slider(
                value = speed,
                onValueChange = { speed = it },
                onValueChangeFinished = { if (playing) restart++ },
                valueRange = 0.5f..1.5f,
                steps = 9,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
