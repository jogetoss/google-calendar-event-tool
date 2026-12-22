package org.joget.gcal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

public class EventDatesTest {

    @Test
    public void singleDayEndIsExclusiveNextDay() {
        EventDates d = EventDates.parse("2026-11-20", "2026-11-20", "yyyy-MM-dd");
        assertEquals("2026-11-20", d.startIso());
        assertEquals("2026-11-20", d.endInclusiveIso());
        assertEquals("2026-11-21", d.endExclusiveIso());
    }

    @Test
    public void multiDayEndIsLastDayPlusOne() {
        EventDates d = EventDates.parse("2026-11-20", "2026-11-22", "yyyy-MM-dd");
        assertEquals("2026-11-20", d.startIso());
        assertEquals("2026-11-23", d.endExclusiveIso());
    }

    @Test
    public void endExclusiveCrossesMonthAndYear() {
        assertEquals("2026-12-01", EventDates.parse("2026-11-29", "2026-11-30", "yyyy-MM-dd").endExclusiveIso());
        assertEquals("2027-01-01", EventDates.parse("2026-12-31", "2026-12-31", "yyyy-MM-dd").endExclusiveIso());
    }

    @Test
    public void parsesDayFirstFormat() {
        EventDates d = EventDates.parse("03/02/2026", "04/02/2026", "dd/MM/yyyy");
        assertEquals("2026-02-03", d.startIso());
        assertEquals("2026-02-05", d.endExclusiveIso());
    }

    @Test
    public void trimsWhitespace() {
        EventDates d = EventDates.parse("  2026-11-20 ", " 2026-11-20\n", " yyyy-MM-dd ");
        assertEquals("2026-11-21", d.endExclusiveIso());
    }

    @Test
    public void rejectsValueThatDoesNotMatchFormat() {
        expectError(() -> EventDates.parse("20/11/2026", "2026-11-20", "yyyy-MM-dd"), "Start date '20/11/2026'");
    }

    @Test
    public void rejectsEndBeforeStart() {
        expectError(() -> EventDates.parse("2026-11-22", "2026-11-20", "yyyy-MM-dd"), "is before start date");
    }

    @Test
    public void rejectsEmptyDates() {
        expectError(() -> EventDates.parse("", "2026-11-20", "yyyy-MM-dd"), "Start date is empty");
        expectError(() -> EventDates.parse("2026-11-20", null, "yyyy-MM-dd"), "End date is empty");
    }

    @Test
    public void rejectsInvalidPattern() {
        expectError(() -> EventDates.parse("2026-11-20", "2026-11-20", "not-a-pattern{"), "Invalid date format");
    }

    @Test
    public void rejectsImpossibleDate() {
        expectError(() -> EventDates.parse("2026-02-30", "2026-03-01", "yyyy-MM-dd"), "does not match");
    }

    static void expectError(Runnable action, String messagePart) {
        try {
            action.run();
            fail("Expected IllegalArgumentException containing: " + messagePart);
        } catch (IllegalArgumentException e) {
            org.junit.Assert.assertTrue("Message was: " + e.getMessage(), e.getMessage().contains(messagePart));
        }
    }
}
