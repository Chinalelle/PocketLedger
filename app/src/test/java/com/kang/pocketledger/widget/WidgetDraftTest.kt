package com.kang.pocketledger.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class WidgetDraftTest {
    private fun WidgetDraft.type(input: String) = input.fold(this) { draft, key ->
        draft.press(key.toString())
    }

    @Test fun leadingDecimalAndExactCents() {
        val draft = WidgetDraft.create(3).type(".05")
        assertEquals("0.05", draft.amount)
        assertEquals(5L, draft.positiveFen)
    }

    @Test fun noChargeForEmptyOrZero() {
        listOf("", "0", "000", ".", "0.", "0.00").forEach {
            assertNull(WidgetDraft.create(1).type(it).positiveFen)
        }
    }

    @Test fun normalizeLeadingZerosWithoutLosingFraction() {
        val draft = WidgetDraft.create(5).type("00012..30")
        assertEquals("12.30", draft.amount)
        assertEquals(1230L, draft.positiveFen)
        assertSame(draft, draft.press("7"))
        assertSame(draft, draft.press("."))
    }

    @Test fun wholeAmountWithTrailingDotCanBeSaved() {
        assertEquals(900L, WidgetDraft.create(1).type("9.").positiveFen)
    }

    @Test fun deleteDecimalAndInteger() {
        val draft = WidgetDraft.create(1).type("2.3")
        val dot = draft.press(WidgetDraft.BACKSPACE)
        assertEquals("2.", dot.amount)
        val integer = dot.press(WidgetDraft.BACKSPACE)
        assertEquals("2", integer.amount)
        val empty = integer.press(WidgetDraft.BACKSPACE)
        assertEquals("", empty.amount)
        assertSame(empty, empty.press(WidgetDraft.BACKSPACE))
    }

    @Test fun amountBoundAndNonKeyInputs() {
        val draft = WidgetDraft.create(1).type("123456789.999")
        assertEquals("1234567.99", draft.amount)
        assertEquals(123456799L, draft.positiveFen)
        for (key in listOf("", "00", "tag", "1e7", "-")) assertSame(draft, draft.press(key))
    }

    @Test fun changedThenReenteredAmountInvalidatesOldEditor() {
        val old = WidgetDraft.create(17).type("32.71")
        val current = old.press(WidgetDraft.BACKSPACE).press("1")
        assertEquals(old.amount, current.amount)
        assertEquals(17, current.widgetId)
        assertNotEquals(old.token, current.token)
    }

    @Test fun widgetInstancesAndNewEntriesHaveDistinctVersions() {
        val first = WidgetDraft.create(47).type("2.83")
        val second = WidgetDraft.create(49).type("2.83")
        assertEquals(47, first.widgetId)
        assertEquals(49, second.widgetId)
        assertNotEquals(first.token, second.token)
        assertNotEquals(first.token, WidgetDraft.create(47).type("2.83").token)
    }
}
