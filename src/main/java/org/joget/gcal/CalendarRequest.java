package org.joget.gcal;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** A Calendar v3 events request, described without sending it (so it can be unit tested). */
public final class CalendarRequest {

    static final String BASE_URL = "https://www.googleapis.com/calendar/v3";

    private final String method;
    private final String url;
    private final String body;

    private CalendarRequest(String method, String url, String body) {
        this.method = method;
        this.url = url;
        this.body = body;
    }

    /** POST /calendars/{calendarId}/events */
    public static CalendarRequest create(String calendarId, JSONObject event) {
        return new CalendarRequest("POST", BASE_URL + "/calendars/" + encode(calendarId) + "/events", event.toString());
    }

    /** PUT /calendars/{calendarId}/events/{eventId} (full replace of the event) */
    public static CalendarRequest update(String calendarId, String eventId, JSONObject event) {
        return new CalendarRequest("PUT", BASE_URL + "/calendars/" + encode(calendarId) + "/events/" + encode(eventId), event.toString());
    }

    /** GET /calendars/{calendarId}/events/{eventId} (read one event) */
    public static CalendarRequest get(String calendarId, String eventId) {
        return new CalendarRequest("GET", BASE_URL + "/calendars/" + encode(calendarId) + "/events/" + encode(eventId), "");
    }

    static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public String getMethod() {
        return method;
    }

    public String getUrl() {
        return url;
    }

    public String getBody() {
        return body;
    }
}
