package com.quranpedia.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Surah(
    val nomor: Int, val nama: String, val namaLatin: String, val jumlahAyat: Int,
    val tempatTurun: String, val arti: String, val deskripsi: String, val audioFull: Map<String, String>
)

data class Ayat(
    val nomorAyat: Int, val teksArab: String, val teksLatin: String, val teksIndonesia: String,
    val audio: Map<String, String>
)

data class JuzInfo(val juz: Int, val startSurah: Int, val startAyat: Int, val endSurah: Int, val endAyat: Int, val ayahCount: Int)

object QuranRepo {
    private var surahIndex: List<Surah>? = null
    private var juzIndex: List<JuzInfo>? = null
    private var ayatCache = HashMap<Int, List<Ayat>>()
    private var qoriCache: List<Pair<String, String>>? = null

    private fun readAsset(c: Context, path: String): String =
        c.assets.open(path).bufferedReader().use { it.readText() }

    fun surahs(c: Context): List<Surah> {
        surahIndex?.let { return it }
        val out = ArrayList<Surah>()
        try {
            val root = JSONObject(readAsset(c, "quran_data/surah_index.json"))
            val arr = root.getJSONArray("surah")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Surah(
                    o.getInt("nomor"), o.getString("nama"), o.getString("namaLatin"),
                    o.getInt("jumlahAyat"), o.getString("tempatTurun"), o.getString("arti"),
                    o.optString("deskripsi"), readAudioMap(o.optJSONObject("audioFull"))
                ))
            }
        } catch (e: Exception) { /* fallback empty */ }
        surahIndex = out
        return out
    }

    private fun readAudioMap(o: JSONObject?): Map<String, String> {
        val m = HashMap<String, String>()
        if (o == null) return m
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = o.optString(k)
            if (v.isNotEmpty()) m[k] = v
        }
        return m
    }

    fun surah(c: Context, nomor: Int): Surah? = surahs(c).firstOrNull { it.nomor == nomor }

    fun juz(c: Context): List<JuzInfo> {
        juzIndex?.let { return it }
        val out = ArrayList<JuzInfo>()
        try {
            val root = JSONObject(readAsset(c, "quran_data/juz_index.json"))
            val arr = root.getJSONArray("juz")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(JuzInfo(
                    o.getInt("juz"), o.getInt("startSurah"), o.getInt("startAyat"),
                    o.getInt("endSurah"), o.getInt("endAyat"), o.getInt("ayahCount")
                ))
            }
        } catch (e: Exception) { }
        juzIndex = out
        return out
    }

    fun ayat(c: Context, surah: Int): List<Ayat> {
        ayatCache[surah]?.let { return it }
        val out = ArrayList<Ayat>()
        try {
            val root = JSONObject(readAsset(c, "quran_data/surah_%03d.json".format(surah)))
            val arr = root.getJSONArray("ayat")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Ayat(
                    o.getInt("nomorAyat"), o.getString("teksArab"),
                    o.getString("teksLatin"), o.getString("teksIndonesia"),
                    readAudioMap(o.optJSONObject("audio"))
                ))
            }
        } catch (e: Exception) { }
        ayatCache[surah] = out
        return out
    }

    fun qoriList(c: Context): List<Pair<String, String>> {
        qoriCache?.let { return it }
        val out = ArrayList<Pair<String, String>>()
        try {
            val root = JSONObject(readAsset(c, "quran_data/qori.json"))
            val arr = root.getJSONArray("qori")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(o.getString("id") to o.getString("nama"))
            }
        } catch (e: Exception) { }
        qoriCache = out
        return out
    }

    fun verseOfDay(c: Context, seed: Long): Pair<Int, Ayat>? {
        val list = surahs(c)
        if (list.isEmpty()) return null
        val total = 6236
        var idx = ((seed % total + total) % total).toInt()
        for (s in list) {
            val a = ayat(c, s.nomor)
            if (idx < a.size) return s.nomor to a[idx]
            idx -= a.size
        }
        return null
    }

    fun doaQurani(c: Context): List<Pair<String, Ayat>> {
        val refs = listOf(
            2 to 201, 2 to 286, 3 to 8, 3 to 53, 3 to 147, 7 to 23, 14 to 40, 25 to 74, 40 to 191
        )
        val out = ArrayList<Pair<String, Ayat>>()
        for ((s, a) in refs) {
            val ay = ayat(c, s).firstOrNull { it.nomorAyat == a }
            if (ay != null) out.add("$s:$a" to ay)
        }
        return out
    }

    fun searchSurahTerm(c: Context, q: String): List<Surah> {
        val term = q.trim().lowercase()
        if (term.isEmpty()) return surahs(c)
        return surahs(c).filter {
            it.namaLatin.lowercase().contains(term) || it.arti.lowercase().contains(term) ||
                it.nomor.toString() == term || it.nama.contains(q.trim())
        }
    }

    fun searchAyah(c: Context, q: String, limit: Int = 60): List<Triple<Int, Ayat, String?>> {
        val term = q.trim().lowercase()
        val out = ArrayList<Triple<Int, Ayat, String?>>()
        if (term.length < 2) return out
        for (s in surahs(c)) {
            val matchedSurahName = s.namaLatin.lowercase().contains(term)
            for (a in ayat(c, s.nomor)) {
                val inLatin = a.teksLatin.lowercase().contains(term)
                val inArti = a.teksIndonesia.lowercase().contains(term)
                val inArab = a.teksArab.contains(q.trim())
                if (inLatin || inArti || inArab || matchedSurahName) {
                    val snippet = when {
                        inLatin -> a.teksLatin
                        inArti -> a.teksIndonesia
                        else -> a.teksIndonesia
                    }
                    out.add(Triple(s.nomor, a, snippet))
                    if (out.size >= limit) return out
                }
            }
        }
        return out
    }

    fun integrityOk(c: Context): Boolean {
        val s = surahs(c)
        if (s.size != 114) return false
        if (s.sumOf { it.jumlahAyat } != 6236) return false
        if (juz(c).size != 30) return false
        return ayat(c, 1).size == 7 && ayat(c, 114).size == 6
    }

    fun audioUrl(a: Ayat, qori: String): String? {
        a.audio[qori]?.let { return it }
        return a.audio.values.firstOrNull()
    }
}
