package ru.tanukihitokiri.plastinka.search

import java.text.Normalizer
import java.util.Locale
import ru.tanukihitokiri.plastinka.data.Track
import kotlin.math.*

/** Search folding, phonetic matching and bounded optimal-string-alignment distance. */
object FuzzySearch {
    private val translit = mapOf('а' to "a",'б' to "b",'в' to "v",'г' to "g",'д' to "d",'е' to "e",'ж' to "zh",'з' to "z",'и' to "i",'й' to "i",'к' to "k",'л' to "l",'м' to "m",'н' to "n",'о' to "o",'п' to "p",'р' to "r",'с' to "s",'т' to "t",'у' to "u",'ф' to "f",'х' to "h",'ц' to "ts",'ч' to "ch",'ш' to "sh",'щ' to "shch",'ъ' to "",'ы' to "y",'ь' to "",'э' to "e",'ю' to "yu",'я' to "ya",'є' to "ye",'ґ' to "g",'і' to "i")
    fun plain(text: String): String {
        val input = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFKD)
        val out = StringBuilder()
        for (c in input) when {
            Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> Unit
            c in translit -> out.append(translit.getValue(c))
            c.isLetterOrDigit() -> out.append(c)
            c.isWhitespace() && out.isNotEmpty() && out.last() != ' ' -> out.append(' ')
        }
        return out.toString().trim()
    }
    private fun collapse(s: String): String = buildString { for (c in s) if (isEmpty() || last() != c || !c.isLetter()) append(c) }
    fun skeleton(s: String): String {
        val input = collapse(s); val out = StringBuilder(); var i = 0
        while (i < input.length) {
            val rest = input.substring(i)
            val (value, n) = when {
                rest.startsWith("dzh") -> "j" to 3
                rest.startsWith("kh") -> "h" to 2
                rest.startsWith("ch") -> "ch" to 2
                input[i] == 'c' || input[i] == 'q' -> "k" to 1
                input[i] == 'x' -> "ks" to 1
                input[i] == 'y' -> "i" to 1
                else -> input[i].toString() to 1
            }
            out.append(value); i += n
        }
        return collapse(out.toString())
    }
    fun phonetic(plain: String): String {
        val input = StringBuilder(); var i = 0
        while (i < plain.length) {
            val c = plain[i]
            if ((c == 'e' || c == 'o') && i + 1 < plain.length && plain[i + 1] == c) {
                val replacement = if (c == 'e') 'i' else 'u'
                if (input.isEmpty() || input.last() != replacement) input.append(replacement)
                while (i < plain.length && plain[i] == c) i++
            } else { if (input.isEmpty() || input.last() != c || !c.isLetter()) input.append(c); i++ }
        }
        val s = input.toString(); val out = StringBuilder(); i = 0
        while (i < s.length) {
            val rest = s.substring(i)
            val (value, n) = when {
                rest.startsWith("shch") -> "sh" to 4
                rest.startsWith("dzh") -> "j" to 3
                rest.startsWith("zh") -> "j" to 2
                rest.startsWith("kh") -> "h" to 2
                rest.startsWith("ph") -> "f" to 2
                rest.startsWith("th") -> "t" to 2
                rest.startsWith("ch") -> "ch" to 2
                rest.startsWith("ck") -> "k" to 2
                rest.startsWith("ei") || rest.startsWith("ey") || rest.startsWith("ay") -> "ai" to 2
                rest.startsWith("ea") -> "i" to 2
                rest.startsWith("ou") -> "u" to 2
                rest.startsWith("au") -> "o" to 2
                s[i] == 'c' && i + 1 < s.length && s[i+1] in "iey" -> "s" to 1
                s[i] == 'c' || s[i] == 'q' -> "k" to 1
                s[i] == 'x' -> "ks" to 1
                s[i] == 'w' -> "v" to 1
                s[i] == 'y' -> "i" to 1
                else -> s[i].toString() to 1
            }
            out.append(value); i += n
        }
        return collapse(out.toString())
    }
    private const val en = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`"
    private const val ru = "йцукенгшщзхъфывапролджэячсмитьбюё"
    fun switchLayout(text: String): String? {
        val s = text.lowercase(Locale.ROOT)
        val latin = s.count { it in en }; val cyr = s.count { it in ru }
        val from = if (latin >= cyr) en else ru; val to = if (latin >= cyr) ru else en
        var changed = 0
        val result = buildString { for (c in s) { val idx = from.indexOf(c); if (idx >= 0) { append(to[idx]); changed++ } else append(c) } }
        return result.takeIf { changed >= 3 && it.count { c -> c.isLetterOrDigit() } >= 3 }
    }
    fun letterMask(s: String): Int { var mask = 0; for (c in s) { val bit = when (c) { in 'a'..'z' -> c - 'a'; in '0'..'9' -> 26 + (c - '0') % 6; else -> -1 }; if (bit >= 0) mask = mask or (1 shl bit) }; return mask }
    data class Distances(val full: Int, val prefix: Int, val prefixLength: Int)
    fun editDistances(a: String, b: String, limit: Int, computePrefix: Boolean = true): Distances {
        require(limit >= 0)
        val fail = limit + 1; val n = a.length; val m = if (computePrefix) min(b.length, n + limit) else b.length
        if (!computePrefix && abs(n - b.length) > limit) return Distances(fail, fail, 0)
        var prev2 = IntArray(m + 1); var prev = IntArray(m + 1) { it }; var cur = IntArray(m + 1)
        for (i in 1..n) {
            cur[0] = i
            for (j in 1..m) {
                var v = minOf(prev[j] + 1, cur[j-1] + 1, prev[j-1] + if (a[i-1] == b[j-1]) 0 else 1)
                if (i > 1 && j > 1 && a[i-1] == b[j-2] && a[i-2] == b[j-1]) v = min(v, prev2[j-2] + 1)
                cur[j] = v
            }
            val tmp = prev2; prev2 = prev; prev = cur; cur = tmp
        }
        var best = fail; var length = 0
        if (computePrefix) for (j in max(0, n-limit)..min(m, n+limit)) if (prev[j] < best) { best = prev[j]; length = j }
        return Distances(if (b.length <= m) min(prev[b.length], fail) else fail, best, length)
    }
    fun damerauLevenshtein(a: String, b: String, limit: Int): Int = editDistances(a, b, limit, false).full
    private fun match(hay: String, needle: String): Double {
        if (needle.isEmpty()) return 0.0
        var best = 0.0; var pos = hay.indexOf(needle)
        while (pos >= 0) {
            val start = pos == 0 || hay[pos-1] == ' '; val end = pos+needle.length == hay.length || hay[pos+needle.length] == ' '
            val v = if (start && end) { if (pos == 0) 1.0 else 0.985 } else if (start) { val e = hay.indexOf(' ', pos).let { if (it < 0) hay.length else it }; (if (pos == 0) 0.87 else 0.85) + 0.1 * needle.length / (e-pos) } else 0.78
            best = max(best, v); pos = hay.indexOf(needle, pos+1)
        }
        return best
    }
    data class Result(val value: Double, val strict: Boolean)
    /** Fields are independently weighted; tokens may match different fields. */
    fun score(fields: List<Pair<String, Double>>, query: String): Result {
        val q = plain(query); if (q.isEmpty()) return Result(0.0, false)
        val tokens = q.split(' '); val ph = phonetic(q); var sum = 0.0; var matched = 0; var strong = 0
        val prepared = fields.map { (text, weight) -> val p = plain(text); Triple(p, phonetic(p), weight) }
        for (word in tokens) {
            val sk = skeleton(word); val qp = phonetic(word); val limit = when (qp.length) { in 0..3 -> 0; in 4..6 -> 1; in 7..9 -> 2; else -> min(3, qp.length/3) }
            var best = 0.0
            for ((p, fp, weight) in prepared) {
                var s = maxOf(match(p, word), if (sk.length >= min(2,word.length)) match(skeleton(p), sk)*0.98 else 0.0, if (qp.length >= min(2,word.length)) match(fp, qp)*0.96 else 0.0)
                if (limit > 0 && s < 0.72) for (w in fp.split(' ')) {
                    if (w.length < 4 || (letterMask(qp) and letterMask(w).inv()).countOneBits() > limit) continue
                    val full = abs(qp.length-w.length) <= limit; val prefix = w.length > qp.length && qp.length >= 5
                    if (!full && !prefix) continue
                    val d = editDistances(qp,w,limit,prefix)
                    val f = if (full && d.full <= limit) 0.56 + 0.16*(1.0-d.full.toDouble()/max(qp.length,w.length)) else if (prefix && d.prefix <= limit) 0.50 + 0.14*(1.0-d.prefix.toDouble()/max(d.prefixLength,1)) else 0.0
                    s = max(s, f)
                }
                best = max(best, s*weight)
            }
            if (best > 0) { matched++; sum += best; if (best >= 0.65) strong++ }
        }
        if (matched < tokens.size && ph.replace(" ", "").length >= 4) {
            val joined = ph.replace(" ", "")
            val best = prepared.maxOfOrNull { (_, p, weight) -> val h = p.replace(" ", ""); if (h.contains(joined)) (0.80 + 0.14*joined.length.toDouble()/max(h.length,1))*weight else 0.0 } ?: 0.0
            if (best > 0) return Result(best, true)
        }
        if (matched == tokens.size) {
            var total = sum / tokens.size
            for ((p, fp, weight) in prepared) {
                val bonus = when { p == q || fp == ph -> 0.18; p.startsWith(q) || fp.startsWith(ph) -> 0.10; tokens.size >= 2 && (p.contains(q) || fp.contains(ph)) -> 0.06; else -> 0.0 }
                if (bonus > 0) { total += bonus*weight; break }
            }
            return Result(total, true)
        }
        val minRequired = ceil(tokens.size*0.6).toInt()
        return if (tokens.size >= 2 && strong > 0 && matched >= minRequired) Result(sum/tokens.size * matched/tokens.size * 0.45, false) else Result(0.0,false)
    }
    fun fuzzyFilter(tracks: List<Track>, query: String): List<Track> {
        if (plain(query).isEmpty()) return tracks
        val primary = tracks.map { score(listOf(it.title to 1.0, it.artist to 0.94), query) }
        val fallback = if (primary.none { it.strict }) switchLayout(query)?.let { switched -> tracks.map { score(listOf(it.title to 1.0, it.artist to 0.94), switched).let { r -> r.copy(value = r.value*0.92) } } } else null
        val combined = tracks.indices.map { i -> val a = primary[i]; val b = fallback?.get(i); if (b != null && (b.strict && !a.strict || b.strict == a.strict && b.value > a.value)) b else a }
        val strictCount = combined.count { it.strict && it.value > 0 }
        return tracks.indices.filter { combined[it].value > 0 && (combined[it].strict || strictCount < 3) }.sortedWith(compareByDescending<Int> { combined[it].value }.thenBy { it }).map { tracks[it] }
    }
}
fun fuzzyFilter(tracks: List<Track>, query: String): List<Track> = FuzzySearch.fuzzyFilter(tracks, query)
