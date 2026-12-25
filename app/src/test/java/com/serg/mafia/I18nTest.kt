package com.serg.mafia

import com.serg.mafia.model.Role
import com.serg.mafia.ui.Lang
import com.serg.mafia.ui.STRINGS
import com.serg.mafia.ui.tr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Перевірка українського словника (зараз підтримується лише UK). */
class I18nTest {

    @Test
    fun `у кожної ролі є назва і підказка українською`() {
        Role.entries.forEach { role ->
            assertTrue(role.titleKey in STRINGS[Lang.UK]!!)
            assertTrue(role.hintKey in STRINGS[Lang.UK]!!)
        }
    }

    @Test
    fun `мова інтерфейсу завжди українська`() {
        assertEquals(listOf(Lang.UK), Lang.entries)
        assertEquals(Lang.UK, Lang.of(null))
        assertEquals(Lang.UK, Lang.of("ru"))
        assertEquals(Lang.UK, Lang.of("en"))
        assertEquals(Lang.UK, Lang.of("uk"))
    }

    @Test
    fun `підстановки працюють`() {
        assertEquals("Гравець 3", tr(Lang.UK, "player_n", 3))
    }

    @Test
    fun `невідомий ключ повертає сам ключ`() {
        assertEquals("no_such_key", tr(Lang.UK, "no_such_key"))
    }

    @Test
    fun `перемога міста пишеться з кириличною і`() {
        val text = tr(Lang.UK, "win_red")
        assertEquals("Перемогло місто", text)
        assertTrue(text.contains('\u0456'))
        assertFalse(text.contains('i'))
    }

    @Test
    fun `українські рядки не містять латинську i замість кириличної`() {
        val ukStrings = STRINGS[Lang.UK]!!
        val cyrillicWithLatinI = Regex("([а-яА-ЯёЁіїєґІЇЄҐ]*[iI][а-яА-ЯёЁіїєґІЇЄҐ]+|[а-яА-ЯёЁіїєґІЇЄҐ]+[iI][а-яА-ЯёЁіїєґІЇЄҐ]*)")
        val errors = mutableListOf<String>()
        ukStrings.forEach { (key, value) ->
            if (cyrillicWithLatinI.containsMatchIn(value)) {
                errors += "$key: $value"
            }
        }
        assertTrue("Знайдено українські слова з латинською i: $errors", errors.isEmpty())
    }

    @Test
    fun `усі виклики t та LogEntry відповідають кількості аргументів у словнику`() {
        val srcDir = listOf(
            java.io.File("src/main"),
            java.io.File("app/src/main"),
        ).firstOrNull { it.exists() } ?: return

        val specRegex = Regex("""%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sdfx]""")
        val uk = STRINGS[Lang.UK]!!

        fun parseCallArgs(txt: String, openParen: Int): List<String> {
            var depth = 1
            var i = openParen + 1
            var inStr = false
            var esc = false
            val args = mutableListOf<String>()
            val cur = StringBuilder()
            while (i < txt.length && depth > 0) {
                val ch = txt[i]
                when {
                    esc -> { cur.append(ch); esc = false }
                    ch == '\\' -> { cur.append(ch); esc = true }
                    ch == '"' -> { inStr = !inStr; cur.append(ch) }
                    inStr -> cur.append(ch)
                    ch in "([{" -> { depth++; cur.append(ch) }
                    ch in ")]}" -> {
                        depth--
                        if (depth == 0) {
                            val s = cur.toString().trim()
                            if (s.isNotEmpty()) args += s
                            break
                        }
                        cur.append(ch)
                    }
                    ch == ',' && depth == 1 -> {
                        args += cur.toString().trim()
                        cur.clear()
                    }
                    else -> cur.append(ch)
                }
                i++
            }
            return args
        }

        val callRegex = Regex("""\b(t|tr|LogEntry)\(""")
        val keyRegex = Regex("""^"([a-z0-9_]+)"$""")
        val issues = mutableListOf<String>()

        srcDir.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val txt = file.readText()
            callRegex.findAll(txt).forEach { m ->
                val fn = m.groupValues[1]
                val args = parseCallArgs(txt, m.range.last)
                val keyIdx = if (fn == "tr") 1 else 0
                val keyMatch = args.getOrNull(keyIdx)?.let { keyRegex.matchEntire(it) } ?: return@forEach
                val key = keyMatch.groupValues[1]
                val tmpl = uk[key]
                if (tmpl == null) {
                    issues += "${file.name}: missing key '$key'"
                    return@forEach
                }
                val expected = specRegex.findAll(tmpl).count()
                val rest = args.drop(keyIdx + 1)
                if (rest.firstOrNull()?.startsWith("*") == true) return@forEach
                val argc = if (fn == "LogEntry") {
                    val first = rest.firstOrNull()
                    when {
                        first == null -> 0
                        first.startsWith("listOf(") -> parseCallArgs(first, first.indexOf('(')).size
                        else -> return@forEach
                    }
                } else {
                    rest.size
                }
                if (argc != expected) {
                    issues += "${file.name}: $fn(\"$key\") expected $expected args, got $argc"
                }
            }
        }
        assertTrue("Невідповідності форматних аргументів: $issues", issues.isEmpty())
    }
}
