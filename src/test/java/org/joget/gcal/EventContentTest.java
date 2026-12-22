package org.joget.gcal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import org.junit.Test;

public class EventContentTest {

    /** Stand-in for AppUtil.processHashVariable: replaces #key# tokens from a map. */
    private static java.util.function.UnaryOperator<String> hash(Map<String, String> values) {
        return text -> {
            String out = text;
            for (Map.Entry<String, String> e : values.entrySet()) {
                out = out.replace("#" + e.getKey() + "#", e.getValue());
            }
            return out;
        };
    }

    private static final Map<String, String> VALUES = Map.of(
            "form.leave.employee_name", "Akash Fredric",
            "form.leave.type", "Annual Leave");

    @Test
    public void titleIsTemplatedFromHashVariables() {
        EventContent c = EventContent.build("#form.leave.employee_name# on Leave", null, null, hash(VALUES));
        assertEquals("Akash Fredric on Leave", c.getSummary());
        assertEquals("", c.getDescription());
    }

    @Test
    public void descriptionIsTemplated() {
        EventContent c = EventContent.build("#form.leave.employee_name# on Leave",
                "Type: #form.leave.type#", null, hash(VALUES));
        assertEquals("Type: Annual Leave", c.getDescription());
    }

    @Test
    public void halfDaySuffixIsAppendedWithSpace() {
        EventContent c = EventContent.build("#form.leave.employee_name# on Leave", null, "(AM)", hash(VALUES));
        assertEquals("Akash Fredric on Leave (AM)", c.getSummary());
    }

    @Test
    public void blankSuffixIsIgnored() {
        EventContent c = EventContent.build("Leave", null, "   ", hash(VALUES));
        assertEquals("Leave", c.getSummary());
    }

    @Test
    public void nullHashResultIsTreatedAsEmpty() {
        EventContent c = EventContent.build("Leave", "#missing#", null, text -> text.equals("#missing#") ? null : text);
        assertEquals("Leave", c.getSummary());
        assertEquals("", c.getDescription());
    }

    @Test
    public void emptyTitleIsRejected() {
        try {
            EventContent.build("   ", null, null, hash(VALUES));
            org.junit.Assert.fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("Event title is empty"));
        }
    }
}
