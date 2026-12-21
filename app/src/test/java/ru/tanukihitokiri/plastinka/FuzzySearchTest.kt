package ru.tanukihitokiri.plastinka

import org.junit.Assert.*
import org.junit.Test
import ru.tanukihitokiri.plastinka.data.Track
import ru.tanukihitokiri.plastinka.search.FuzzySearch

class FuzzySearchTest {
    private val rows = listOf(
        Track(1,"New N3on","Playboi Carti",0), Track(2,"Sad!","XXXTentacion",0),
        Track(3,"Minor","Miyagi & Эндшпиль",0), Track(4,"Горгород","Oxxxymiron",0),
        Track(5,"Вечеринка","Скриптонит",0), Track(6,"Группа крови","Кино",0),
        Track(7,"Creep","Radiohead",0), Track(8,"Black Siemens","PHARAOH",0),
        Track(9,"Blinding Lights","The Weeknd",0), Track(10,"HUMBLE","Kendrick Lamar",0),
        Track(11,"Самая самая","Egor Kreed",0), Track(12,"Baby (Remix)","LSP",0),
        Track(13,"Infinitive","Some Band",0), Track(14,"Drop It","Snoop Dogg",0)
    )
    private fun first(q: String, id: Long) = assertEquals(q, id, FuzzySearch.fuzzyFilter(rows,q).firstOrNull()?.mediaId)
    @Test fun phoneticRussianToEnglish() {
        listOf("плейбой карти" to 1L, "тентасион" to 2L, "миаги" to 3L, "фараон" to 8L, "викенд" to 9L, "кендрик" to 10L, "оксимирон" to 4L, "радиохед" to 7L, "снуп" to 14L, "крид" to 11L).forEach { (q,id) -> first(q,id) }
    }
    @Test fun typosAndPrefixes() { listOf("оксмирон" to 4L, "скрпт" to 5L, "скрптон" to 5L, "скриптанит" to 5L, "radiehead" to 7L).forEach { (q,id) -> first(q,id) } }
    @Test fun keyboardLayout() { first("rbyj",6); first("crhbgnjybn",5); assertEquals(listOf(12L),FuzzySearch.fuzzyFilter(rows,"baby").map { it.mediaId }); assertNull(FuzzySearch.switchLayout("ab")); assertEquals("rbyj", FuzzySearch.switchLayout("кино")) }
    @Test fun joinedWords() { first("playboicarti",1); first("группакрови",6) }
    @Test fun ranking() {
        val t = listOf(Track(1,"Радиохэд","",0),Track(2,"Best of Radiohead","",0),Track(3,"Radiohead Live","",0),Track(4,"Radiohead","",0))
        assertEquals(listOf(4L,3L,2L,1L),FuzzySearch.fuzzyFilter(t,"radiohead").map { it.mediaId })
    }
    @Test fun emptyAndGarbage() { assertEquals(rows,FuzzySearch.fuzzyFilter(rows,"  ")); assertTrue(FuzzySearch.fuzzyFilter(rows,"zzqxjvzz").isEmpty()) }
    @Test fun distances() { assertEquals(1,FuzzySearch.damerauLevenshtein("abcd","abdc",2)); assertEquals(2,FuzzySearch.damerauLevenshtein("abcd","wxyz",1)); val d = FuzzySearch.editDistances("skrpt","skriptonit",1); assertEquals(1,d.prefix); assertEquals(6,d.prefixLength) }
    @Test fun phoneticRules() { assertEquals("snu p",FuzzySearch.phonetic("snoo p")); assertEquals(FuzzySearch.phonetic(FuzzySearch.plain("плейбой")),FuzzySearch.phonetic("playboi")) }
}
