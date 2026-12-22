package org.joget.gcal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CancelledEventTest {

    @Test
    public void getRequestTargetsTheEvent() {
        CalendarRequest r = CalendarRequest.get("a@b.com", "ev1");
        assertEquals("GET", r.getMethod());
        assertEquals("https://www.googleapis.com/calendar/v3/calendars/a%40b.com/events/ev1", r.getUrl());
        assertEquals("", r.getBody());
    }

    @Test
    public void cancelledStatusIsDetected() {
        assertTrue(new GoogleCalendarClient.ApiResponse(200, "{\"id\":\"x\",\"status\":\"cancelled\"}").isCancelled());
        assertFalse(new GoogleCalendarClient.ApiResponse(200, "{\"id\":\"x\",\"status\":\"confirmed\"}").isCancelled());
        assertFalse(new GoogleCalendarClient.ApiResponse(200, "not json").isCancelled());
    }
}
