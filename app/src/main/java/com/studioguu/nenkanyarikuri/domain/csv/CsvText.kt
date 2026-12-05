package com.studioguu.nenkanyarikuri.domain.csv

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** CSV as bytes and as rows of cells, knowing nothing of what the cells mean. */
object CsvText {
    /** The largest file that is read. */
    const val MAX_BYTES = 5 * 1024 * 1024

    /**
     * The most rows with something in them. A file of the app's stays below this within
     * [MAX_BYTES]; one of tiny rows would take more memory than a phone has to spare.
     */
    const val MAX_ROWS = 200_000

    private const val BOM = '﻿'
    private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    /** UTF-8 with a BOM, which Excel needs to read Japanese, and CRLF. */
    fun write(rows: List<List<String>>): ByteArray {
        val text = buildString {
            append(BOM)
            for (row in rows) {
                row.joinTo(this, ",") { quote(it) }
                append("\r\n")
            }
        }
        return text.toByteArray(Charsets.UTF_8)
    }

    private fun quote(cell: String): String {
        val needed = cell.any { it == ',' || it == '"' || it == '\r' || it == '\n' } ||
            cell != cell.trim()
        return if (needed) "\"" + cell.replace("\"", "\"\"") + "\"" else cell
    }

    /** UTF-8, with or without a BOM, else Shift_JIS (as Excel in Japanese saves); null if neither. */
    fun decode(bytes: ByteArray): String? {
        if (bytes.size >= 3 && bytes.copyOf(3).contentEquals(UTF8_BOM)) {
            return strict(bytes, 3, Charsets.UTF_8)
        }
        return strict(bytes, 0, Charsets.UTF_8) ?: strict(bytes, 0, shiftJis)
    }

    /** Windows' form of Shift_JIS where there is one: it has the characters Excel writes. */
    private val shiftJis: Charset
        get() = if (Charset.isSupported("windows-31j")) Charset.forName("windows-31j") else Charset.forName("Shift_JIS")

    private fun strict(bytes: ByteArray, from: Int, charset: Charset): String? = try {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, from, bytes.size - from))
            .toString()
    } catch (e: CharacterCodingException) {
        null
    }

    /** @param number the row as a spreadsheet numbers it, from 1. */
    data class Line(val number: Int, val cells: List<String>)

    /**
     * @param rows those with something in them; empty ones are counted but not kept.
     * @param unclosedAt the row where a quote was opened and never closed, or null.
     * @param tooMany reading stopped at [MAX_ROWS].
     */
    data class Parsed(val rows: List<Line>, val unclosedAt: Int? = null, val tooMany: Boolean = false)

    /** Rows end with CRLF, LF or CR; a quoted cell may hold any of them, commas and doubled quotes. */
    fun parse(text: String): Parsed {
        val rows = mutableListOf<Line>()
        var number = 0
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endCell() {
            row.add(cell.toString())
            cell.setLength(0)
        }
        fun endRow() {
            endCell()
            number++
            if (row.any { it.isNotBlank() }) rows.add(Line(number, row))
            row = mutableListOf()
        }
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c != '"') cell.append(c)
                else if (text.getOrNull(i + 1) == '"') {
                    cell.append('"')
                    i++
                } else quoted = false
            } else {
                when (c) {
                    '"' -> if (cell.isEmpty()) quoted = true else cell.append(c)
                    ',' -> endCell()
                    '\r' -> {
                        if (text.getOrNull(i + 1) == '\n') i++
                        endRow()
                    }
                    '\n' -> endRow()
                    else -> cell.append(c)
                }
            }
            i++
            if (rows.size > MAX_ROWS) return Parsed(rows, tooMany = true)
        }
        if (quoted) return Parsed(rows, unclosedAt = number + 1)
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return Parsed(rows)
    }
}
