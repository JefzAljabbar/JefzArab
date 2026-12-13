package com.jefzarab.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

private val Green = Color(0xFF1B5E20)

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
            }
        }
    }
}

@Composable
fun Arabic(t: String, size: TextUnit = 30.sp, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(
            t, fontSize = size, lineHeight = size * 1.7f, textAlign = TextAlign.Center,
            color = Green, modifier = modifier.fillMaxWidth()
        )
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

/** Mode Normal: tampil seperti halaman buku. */
@Composable
fun NormalMode(lesson: Lesson) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { Spacer(Modifier.height(12.dp)) }
        items(lesson.steps) { s ->
            if (s.ar.isNotBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8E9)),
                    modifier = Modifier.fillMaxWidth()
                ) { Arabic(s.ar, 28.sp, Modifier.padding(14.dp)) }
                Spacer(Modifier.height(8.dp))
            }
            Text(s.text, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Mode Animasi: guru "mengajar" langkah demi langkah, suara + teks isi buku berjalan bersamaan. */
@Composable
fun AnimMode(lesson: Lesson, narrator: Narrator) {
    val steps = lesson.steps
    if (steps.isEmpty()) return
    var idx by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var shown by remember { mutableIntStateOf(0) }
    val step = steps[idx]

    DisposableEffect(Unit) { onDispose { narrator.stop() } }

    LaunchedEffect(idx, playing) {
        if (!playing) {
            narrator.stop()
            return@LaunchedEffect
        }
        shown = 0
        if (step.ar.isNotBlank()) {
            if (!narrator.say(step.ar, true)) delay(1800)
        }
        coroutineScope {
            val typer = launch {
                while (shown < step.text.length) { delay(60); shown++ }
            }
            val spoke = narrator.say(step.text, false)
            if (spoke) typer.cancel() else typer.join()
        }
        shown = step.text.length
        delay(900)
        if (idx < steps.lastIndex) { shown = 0; idx++ } else playing = false
    }

    val text = if (playing) step.text.take(shown) else step.text

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        LinearProgressIndicator(
            progress = { (idx + 1f) / steps.size }, modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Langkah ${idx + 1} dari ${steps.size}",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (narrator.checked && (!narrator.idOk || !narrator.arOk)) {
            Text(
                "Suara " + listOfNotNull(
                    if (!narrator.idOk) "Indonesia" else null,
                    if (!narrator.arOk) "Arab" else null
                ).joinToString(" & ") +
                    " belum terpasang. Pasang di Pengaturan > Text-to-speech. Teks tetap berjalan tanpa suara.",
                style = MaterialTheme.typography.bodySmall, color = Color(0xFFB71C1C),
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            if (step.ar.isNotBlank()) {
                key(idx) {
                    val a = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { a.animateTo(1f, tween(700)) }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8E9)),
                        modifier = Modifier.fillMaxWidth().graphicsLayer {
                            alpha = a.value
                            scaleX = 0.85f + 0.15f * a.value
                            scaleY = 0.85f + 0.15f * a.value
                            translationY = (1f - a.value) * 40f
                        }
                    ) { Arabic(step.ar, 34.sp, Modifier.padding(20.dp)) }
                }
                Spacer(Modifier.height(20.dp))
            }
            Text(text, style = MaterialTheme.typography.bodyLarge, fontSize = 18.sp, lineHeight = 28.sp)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                enabled = idx > 0,
                onClick = { shown = 0; idx-- }
            ) { Text("‹ Sebelumnya") }
            Button(onClick = {
                if (!playing && idx == steps.lastIndex && shown >= step.text.length) idx = 0
                playing = !playing
            }) { Text(if (playing) "Jeda" else "Putar") }
            OutlinedButton(
                enabled = idx < steps.lastIndex,
                onClick = { shown = 0; idx++ }
            ) { Text("Lanjut ›") }
        }
    }
}
