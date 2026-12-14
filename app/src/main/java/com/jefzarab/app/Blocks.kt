package com.jefzarab.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Green = Color(0xFF1B5E20)
private val Ink = Color(0xFF263238)
private val LineC = Color(0xFF616161)

private class Pal(val fill: Color, val line: Color)

private fun pal(c: String): Pal = when (c) {
    "g" -> Pal(Color(0xFFDDEFC4), Color(0xFF7CB342))
    "y" -> Pal(Color(0xFFFFF0A8), Color(0xFFE0B400))
    "b" -> Pal(Color(0xFFD3E3FF), Color(0xFF5B8DEF))
    "o" -> Pal(Color(0xFFFFDDC2), Color(0xFFE59A5B))
    "p" -> Pal(Color(0xFFF8D0E8), Color(0xFFD060A8))
    "r" -> Pal(Color(0xFFFFD0CC), Color(0xFFE06055))
    else -> Pal(Color(0xFFEEEEEE), Color(0xFF9E9E9E))
}

@Composable
fun Arabic(
    t: String, size: TextUnit = 28.sp, modifier: Modifier = Modifier,
    color: Color = Green, bold: Boolean = false
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(
            t, fontSize = size, lineHeight = size * 1.6f, textAlign = TextAlign.Center,
            color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = modifier
        )
    }
}

/** Teks Indonesia dengan potongan Arab diperbesar dan diberi warna. */
fun styled(text: String, base: TextUnit): AnnotatedString = buildAnnotatedString {
    splitRuns(text, keepAll = true).forEach { (p, ar) ->
        if (ar) withStyle(SpanStyle(fontSize = base * 1.35f, color = Green)) { append(p) }
        else append(p)
    }
}

// ---------------- POHON / BAGAN ----------------

@Composable
fun TreeView(root: Node, reveal: Int) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Box(Modifier.widthIn(min = w), contentAlignment = Alignment.TopCenter) {
                TreeNode(root, 0, reveal, Modifier)
            }
        }
    }
}

@Composable
private fun VLine(h: Int = 10) {
    Box(Modifier.width(2.dp).height(h.dp).background(LineC))
}

@Composable
private fun TreeNode(n: Node, depth: Int, reveal: Int, conn: Modifier) {
    val a by animateFloatAsState(
        targetValue = if (depth <= reveal) 1f else 0f,
        animationSpec = tween(500), label = "node"
    )
    Column(Modifier.alpha(a).then(conn), horizontalAlignment = Alignment.CenterHorizontally) {
        NodeBox(n)
        if (n.ar.isNotBlank()) {
            VLine(6)
            Arabic(n.ar, 15.sp, Modifier.widthIn(max = 150.dp), Ink, bold = true)
        }
        if (n.kids.isNotEmpty()) {
            VLine()
            Row(verticalAlignment = Alignment.Top) {
                val last = n.kids.lastIndex
                n.kids.forEachIndexed { i, k ->
                    TreeNode(
                        k, depth + 1, reveal,
                        Modifier
                            .drawBehind {
                                val cx = size.width / 2f
                                val sw = 2.dp.toPx()
                                val sx = if (i == 0) cx else 0f
                                val ex = if (i == last) cx else size.width
                                drawLine(LineC, Offset(sx, 0f), Offset(ex, 0f), sw)
                                drawLine(LineC, Offset(cx, 0f), Offset(cx, 10.dp.toPx()), sw)
                            }
                            .padding(top = 10.dp, start = 3.dp, end = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NodeBox(n: Node) {
    val p = pal(n.c)
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier.widthIn(max = 130.dp)
            .background(p.fill, shape).border(1.5.dp, p.line, shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        n.t.split("\n").forEach { line ->
            if (hasArabic(line)) Arabic(line, 16.sp, color = Ink, bold = true)
            else Text(line, fontSize = 11.sp, color = Ink, textAlign = TextAlign.Center,
                fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------------- TABEL ----------------

@Composable
private fun RowScope.Cell(text: String, bold: Boolean = false, bg: Color = Color.Transparent) {
    Box(
        Modifier.weight(1f).fillMaxHeight().background(bg)
            .border(0.5.dp, Color(0xFF9E9E9E)).padding(horizontal = 4.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        if (hasArabic(text)) Arabic(text, 18.sp, color = Ink, bold = bold)
        else Text(text, fontSize = 12.sp, color = Ink, textAlign = TextAlign.Center,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun TableView(t: Table) {
    val p = pal(t.c)
    Column(Modifier.fillMaxWidth().border(1.dp, Color(0xFF9E9E9E))) {
        if (t.title.isNotBlank()) {
            Box(
                Modifier.fillMaxWidth().background(Color(0xFFFFC832)).padding(6.dp),
                contentAlignment = Alignment.Center
            ) { Text(t.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Ink) }
        }
        if (t.head.isNotEmpty()) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                t.head.forEach { Cell(it, bold = true, bg = p.fill) }
            }
        }
        t.rows.forEach { r ->
            Row(Modifier.height(IntrinsicSize.Min)) { r.forEach { Cell(it) } }
        }
    }
}

// ---------------- DALIL & CATATAN ----------------

@Composable
fun DalilView(d: Dalil) {
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            Modifier.fillMaxWidth().padding(top = 10.dp, end = 6.dp)
                .background(Color(0xFFFFE3D3), shape).border(1.dp, Color(0xFFE59A5B), shape)
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) { Arabic(d.ar, 20.sp, Modifier.fillMaxWidth(), Color(0xFF5D4037)) }
        Box(
            Modifier.offset(x = 10.dp)
                .background(Color(0xFFFFF59D), RoundedCornerShape(6.dp))
                .border(1.dp, Color(0xFFE0B400), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) { Text("Dalilnya", fontSize = 11.sp, color = Ink) }
        if (d.n.isNotBlank()) {
            Box(
                Modifier.align(Alignment.TopEnd).size(28.dp)
                    .background(Color(0xFF90CAF9), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text(d.n, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink) }
        }
    }
}

@Composable
fun NoteView(text: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp)
            .border(1.dp, Color(0xFF424242)).padding(10.dp)
    ) {
        Text("❤ Catatan", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFC62828))
        Text(styled(text, 13.sp), fontSize = 13.sp, lineHeight = 20.sp, color = Ink)
    }
}

// ---------------- SATU LANGKAH PELAJARAN ----------------

/**
 * Dipakai oleh Mode Normal (stage=99, reveal=99: semua tampil)
 * dan Mode Animasi (stage/reveal naik bertahap mengikuti suara).
 * stage: 1=Arab, 2=teks+bagan+tabel, 3=dalil, 4=catatan.
 */
@Composable
fun StepBlocks(s: Step, text: String, stage: Int, reveal: Int, fontSize: TextUnit = 15.sp) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (s.ar.isNotBlank()) {
            AnimatedVisibility(
                visible = stage >= 1,
                enter = fadeIn(tween(600)) + scaleIn(tween(600), initialScale = 0.85f)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8E9)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) { Arabic(s.ar, 28.sp, Modifier.fillMaxWidth().padding(16.dp)) }
            }
        }
        if (text.isNotEmpty()) {
            Text(
                styled(text, fontSize), fontSize = fontSize, lineHeight = fontSize * 1.5f,
                color = Ink, modifier = Modifier.fillMaxWidth()
            )
        }
        s.tree?.let {
            AnimatedVisibility(visible = stage >= 2, enter = fadeIn() + expandVertically()) {
                Box(Modifier.padding(top = 14.dp)) { TreeView(it, reveal) }
            }
        }
        s.table?.let {
            AnimatedVisibility(visible = stage >= 2, enter = fadeIn() + expandVertically()) {
                Box(Modifier.padding(top = 14.dp)) { TableView(it) }
            }
        }
        s.dalil?.let {
            AnimatedVisibility(visible = stage >= 3, enter = fadeIn() + expandVertically()) {
                DalilView(it)
            }
        }
        if (s.note.isNotBlank()) {
            AnimatedVisibility(visible = stage >= 4, enter = fadeIn() + expandVertically()) {
                NoteView(s.note)
            }
        }
    }
}
