package com.studioguu.nenkanyarikuri.ui.theme

import java.io.File
import java.nio.ByteBuffer
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The serif font is cut down to the screen headings (tools/make_fonts.py). When a heading gets a
 * character the file lacks, this fails: run the script again. (Not the failing kind of thing to
 * ship: that character would come out in the device's font.)
 */
class FontSubsetTest {
    // Unit tests run in the module's folder (app/).
    private val module = File(".").absoluteFile.normalize()
    private val serif = File(module, "src/main/res/font/noto_serif_jp_medium_subset.ttf")

    /** The code points the font has a glyph for, from its 'cmap' (formats 4 and 12). */
    private fun codePoints(file: File): Set<Int> {
        val data = ByteBuffer.wrap(file.readBytes())
        val tables = data.getShort(4).toInt()
        var cmap = -1
        for (i in 0 until tables) {
            val at = 12 + i * 16
            if (String(ByteArray(4) { data.get(at + it) }) == "cmap") cmap = data.getInt(at + 8)
        }
        check(cmap >= 0) { "no cmap" }
        val result = mutableSetOf<Int>()
        val subtables = data.getShort(cmap + 2).toInt()
        for (i in 0 until subtables) {
            val start = cmap + data.getInt(cmap + 4 + i * 8 + 4)
            when (data.getShort(start).toInt() and 0xFFFF) {
                4 -> {
                    val segments = (data.getShort(start + 6).toInt() and 0xFFFF) / 2
                    val ends = start + 14
                    val starts = ends + segments * 2 + 2
                    for (s in 0 until segments) {
                        val end = data.getShort(ends + s * 2).toInt() and 0xFFFF
                        val begin = data.getShort(starts + s * 2).toInt() and 0xFFFF
                        if (begin != 0xFFFF) for (c in begin..end) result += c
                    }
                }
                12 -> {
                    val groups = data.getInt(start + 12)
                    for (g in 0 until groups) {
                        val at = start + 16 + g * 12
                        for (c in data.getInt(at)..data.getInt(at + 4)) result += c
                    }
                }
            }
        }
        return result
    }

    private fun headingStrings(): List<String> {
        val names = File(module, "../tools/serif_heading_strings.txt").readLines()
            .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(module, "src/main/res/values/strings.xml"))
        val strings = doc.getElementsByTagName("string")
        val byName = (0 until strings.length).associate {
            val node = strings.item(it)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
        return names.map { name -> requireNotNull(byName[name]) { "no string $name" }.replace(Regex("%\\d\\$[a-z]"), "") }
    }

    @Test
    fun everyCharacterOfTheStoreCaptionsIsInTheSerifFile() {
        val have = codePoints(serif)
        val captions = File(module, "../tools/store_captions.txt").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.substringAfter('\t').replace("|", "") }
        assertTrue("no captions", captions.isNotEmpty())
        val missing = captions.flatMap { text -> text.codePoints().toArray().toList() }
            .filter { it !in have && !Character.isWhitespace(it) }
            .map { String(Character.toChars(it)) }
            .distinct()
        assertTrue("missing from the serif subset (run tools/make_fonts.py): $missing", missing.isEmpty())
    }

    @Test
    fun everyCharacterOfTheScreenHeadingsIsInTheSerifFile() {
        val have = codePoints(serif)
        val missing = headingStrings().flatMap { text -> text.codePoints().toArray().toList() }
            .filter { it !in have && !Character.isWhitespace(it) }
            .map { String(Character.toChars(it)) }
            .distinct()
        assertTrue("missing from the serif subset (run tools/make_fonts.py): $missing", missing.isEmpty())
    }

    @Test
    fun theFileIsASubsetAndHasTheDigitsOfAMonthHeading() {
        val have = codePoints(serif)
        assertTrue(('0'..'9').all { it.code in have })
        // A subset: not the thousands of characters of the whole font.
        assertTrue(have.size < 400)
        assertTrue(serif.length() < 100_000)
    }
}
