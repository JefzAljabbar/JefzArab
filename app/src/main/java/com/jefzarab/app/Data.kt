package com.jefzarab.app

import android.content.Context
import org.json.JSONObject

data class Step(val ar: String, val text: String)
data class Lesson(val title: String, val steps: List<Step>)
data class Book(val id: String, val title: String, val subtitle: String, val lessons: List<Lesson>)
data class Level(val title: String, val books: List<Book>)

/** Seluruh isi buku ada di assets/books.json. Tambah pelajaran cukup edit JSON itu. */
fun loadLevels(ctx: Context): List<Level> {
    val json = ctx.assets.open("books.json").bufferedReader().use { it.readText() }
    val levels = JSONObject(json).getJSONArray("levels")
    return List(levels.length()) { i ->
        val lv = levels.getJSONObject(i)
        val books = lv.getJSONArray("books")
        Level(lv.getString("title"), List(books.length()) { j ->
            val b = books.getJSONObject(j)
            val lessons = b.getJSONArray("lessons")
            Book(b.getString("id"), b.getString("title"), b.optString("subtitle"),
                List(lessons.length()) { k ->
                    val le = lessons.getJSONObject(k)
                    val steps = le.getJSONArray("steps")
                    Lesson(le.getString("title"), List(steps.length()) { m ->
                        val s = steps.getJSONObject(m)
                        Step(s.optString("ar"), s.getString("text"))
                    })
                })
        })
    }
}
