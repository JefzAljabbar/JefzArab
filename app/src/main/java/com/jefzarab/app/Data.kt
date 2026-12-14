package com.jefzarab.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Node(val t: String, val c: String, val ar: String, val kids: List<Node>)
data class Table(val title: String, val head: List<String>, val rows: List<List<String>>, val c: String)
data class Dalil(val ar: String, val n: String)
data class Step(
    val ar: String, val text: String, val tree: Node?, val table: Table?,
    val dalil: Dalil?, val note: String
)
data class Lesson(val title: String, val steps: List<Step>)
data class Book(val id: String, val title: String, val subtitle: String, val lessons: List<Lesson>)
data class Level(val title: String, val books: List<Book>)

fun Node.depth(): Int = if (kids.isEmpty()) 0 else 1 + kids.maxOf { it.depth() }

private fun <T> JSONArray.mapObjs(f: (JSONObject) -> T): List<T> =
    List(length()) { f(getJSONObject(it)) }

private fun JSONArray.strings(): List<String> = List(length()) { getString(it) }

private fun parseNode(o: JSONObject): Node = Node(
    o.getString("t"), o.optString("c", "g"), o.optString("ar"),
    o.optJSONArray("k")?.mapObjs { parseNode(it) } ?: emptyList()
)

private fun parseTable(o: JSONObject): Table {
    val r = o.getJSONArray("rows")
    return Table(
        o.optString("title"),
        o.optJSONArray("head")?.strings() ?: emptyList(),
        List(r.length()) { r.getJSONArray(it).strings() },
        o.optString("c", "y")
    )
}

private fun parseStep(o: JSONObject) = Step(
    o.optString("ar"), o.getString("text"),
    o.optJSONObject("tree")?.let { parseNode(it) },
    o.optJSONObject("table")?.let { parseTable(it) },
    o.optJSONObject("dalil")?.let { Dalil(it.getString("ar"), it.optString("n")) },
    o.optString("note")
)

private fun parseLesson(o: JSONObject) =
    Lesson(o.getString("title"), o.getJSONArray("steps").mapObjs { parseStep(it) })

private fun readAsset(ctx: Context, name: String): String =
    ctx.assets.open(name).bufferedReader().use { it.readText() }

/**
 * assets/books.json  = daftar tingkat & kitab.
 * assets/books/<id>.json = isi pelajaran tiap kitab (lihat "file" pada books.json).
 */
fun loadLevels(ctx: Context): List<Level> {
    val levels = JSONObject(readAsset(ctx, "books.json")).getJSONArray("levels")
    return levels.mapObjs { lv ->
        Level(lv.getString("title"), lv.getJSONArray("books").mapObjs { b ->
            val file = b.optString("file")
            val lessons = if (file.isNotEmpty())
                JSONObject(readAsset(ctx, file)).getJSONArray("lessons").mapObjs { parseLesson(it) }
            else emptyList()
            Book(b.getString("id"), b.getString("title"), b.optString("subtitle"), lessons)
        })
    }
}
