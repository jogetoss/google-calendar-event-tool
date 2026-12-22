package org.joget.gcal;

import org.json.JSONObject;

/** Builds the Google Calendar event resource for an all-day event. */
public final class EventBody {

    private EventBody() {
    }

    /**
     * @param startIso    first leave day (yyyy-MM-dd)
     * @param endExclusiveIso day after the last leave day (yyyy-MM-dd), as Google requires
     * @param description optional; omitted from the JSON when blank
     */
    public static JSONObject build(String summary, String description, String startIso, String endExclusiveIso) {
        JSONObject event = new JSONObject();
        event.put("summary", summary);
        if (description != null && !description.isEmpty()) {
            event.put("description", description);
        }
        event.put("start", new JSONObject().put("date", startIso));
        event.put("end", new JSONObject().put("date", endExclusiveIso));
        return event;
    }
}
