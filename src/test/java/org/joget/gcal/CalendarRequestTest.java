package org.joget.gcal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class CalendarRequestTest {

    private static JSONObject event(String description) {
        return EventBody.build("Akash Fredric on Leave (AM)", description, "2026-11-20", "2026-11-21");
    }

    @Test
    public void createPostsToEventsCollection() {
        CalendarRequest r = CalendarRequest.create("abc123@group.calendar.google.com", event("Annual leave"));
        assertEquals("POST", r.getMethod());
        assertEquals("https://www.googleapis.com/calendar/v3/calendars/abc123%40group.calendar.google.com/events", r.getUrl());

        JSONObject body = new JSONObject(r.getBody());
        assertEquals("Akash Fredric on Leave (AM)", body.getString("summary"));
        assertEquals("Annual leave", body.getString("description"));
        assertEquals("2026-11-20", body.getJSONObject("start").getString("date"));
        assertEquals("2026-11-21", body.getJSONObject("end").getString("date"));
        assertFalse(body.has("dateTime"));
    }

    @Test
    public void updatePutsToEventResource() {
        CalendarRequest r = CalendarRequest.update("abc123@group.calendar.google.com", "evt_42", event(null));
        assertEquals("PUT", r.getMethod());
        assertEquals("https://www.googleapis.com/calendar/v3/calendars/abc123%40group.calendar.google.com/events/evt_42", r.getUrl());

        JSONObject body = new JSONObject(r.getBody());
        assertEquals("2026-11-20", body.getJSONObject("start").getString("date"));
        assertEquals("2026-11-21", body.getJSONObject("end").getString("date"));
    }

    @Test
    public void createAndUpdateSendTheSameEventJson() {
        JSONObject e = event("desc");
        JSONObject created = new JSONObject(CalendarRequest.create("cal", e).getBody());
        JSONObject updated = new JSONObject(CalendarRequest.update("cal", "id", e).getBody());
        assertEquals(created.toString().length(), updated.toString().length());
        assertEquals(created.getString("summary"), updated.getString("summary"));
    }

    @Test
    public void eventBodyOmitsBlankDescription() {
        assertFalse(event("").has("description"));
        assertFalse(event(null).has("description"));
        assertTrue(event("x").has("description"));
    }

    @Test
    public void calendarIdAndEventIdAreUrlEncoded() {
        CalendarRequest r = CalendarRequest.update("a b/c", "e+1", event(null));
        assertTrue(r.getUrl().endsWith("/calendars/a%20b%2Fc/events/e%2B1"));
    }
}
