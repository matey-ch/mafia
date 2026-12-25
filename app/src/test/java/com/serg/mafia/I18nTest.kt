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
}
