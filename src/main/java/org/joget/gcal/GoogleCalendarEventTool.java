package org.joget.gcal;

import java.util.Map;
import java.util.function.UnaryOperator;
import org.joget.apps.app.service.AppUtil;
import org.joget.workflow.model.WorkflowProcessLink;
import org.joget.workflow.model.service.WorkflowManager;
import org.joget.commons.util.LogUtil;
import org.joget.plugin.base.DefaultApplicationPlugin;
import org.joget.workflow.model.WorkflowAssignment;
import org.json.JSONObject;

/**
 * Process tool: creates (or updates) an all-day Google Calendar event for an approved leave.
 * Failures are logged and never thrown, so the workflow always continues.
 */
public class GoogleCalendarEventTool extends DefaultApplicationPlugin {

    public static final String PLUGIN_NAME = "Google Calendar Event Tool";
    public static final String VERSION = "9.0.0";
    private static final String TAG = GoogleCalendarEventTool.class.getName();

    private static final String PROPERTY_OPTIONS = """
        [{
          "title": "Google Calendar Event Tool",
          "properties": [
            {"name": "serviceAccountKey", "label": "Service account key JSON", "type": "password", "required": "True",
             "description": "Paste the full JSON key file of the Google service account. Never logged."},
            {"name": "calendarId", "label": "Calendar ID", "type": "textfield", "required": "True",
             "description": "The shared company calendar ID, e.g. abc123@group.calendar.google.com. Hash variables allowed."},
            {"name": "titleTemplate", "label": "Event title", "type": "textfield", "required": "True",
             "description": "e.g. #form.leave.employee_name# on Leave. Hash variables allowed."},
            {"name": "startDate", "label": "Start date", "type": "textfield", "required": "True",
             "description": "e.g. #form.leave.start_date#. Hash variables allowed."},
            {"name": "endDate", "label": "End date", "type": "textfield", "required": "True",
             "description": "Last leave day, e.g. #form.leave.end_date#. Hash variables allowed."},
            {"name": "dateFormat", "label": "Date format", "type": "textfield", "required": "True", "value": "yyyy-MM-dd",
             "description": "Java date pattern of the start and end values, e.g. yyyy-MM-dd or dd/MM/yyyy."},
            {"name": "descriptionTemplate", "label": "Event description", "type": "textarea", "required": "False",
             "description": "Optional. Hash variables allowed."},
            {"name": "halfDaySuffix", "label": "Half-day suffix", "type": "textfield", "required": "False",
             "description": "Optional text appended to the title, e.g. (AM). Leave empty for full-day leave. Hash variables allowed."},
            {"name": "formDefId", "label": "Form definition ID (to store event ID)", "type": "textfield", "required": "False",
             "description": "Optional. Form that holds the leave record, e.g. leave_form. The process record is updated."},
            {"name": "eventIdField", "label": "Event ID field (to store event ID)", "type": "textfield", "required": "False",
             "description": "Optional. Field ID in the form above where the Google event ID is saved. If it already holds an ID, that event is updated."},
            {"name": "debugMode", "label": "Debug mode", "type": "checkbox", "required": "False",
             "options": [{"value": "true", "label": "Log request and response status (never the key or tokens)"}]}
          ]
        }]
        """;

    @Override
    public String getName() {
        return PLUGIN_NAME;
    }

    @Override
    public String getVersion() {
        return VERSION;
    }

    @Override
    public String getDescription() {
        return "Creates or updates an all-day Google Calendar event when a leave is approved.";
    }

    @Override
    public String getLabel() {
        return PLUGIN_NAME;
    }

    @Override
    public String getPropertyOptions() {
        return PROPERTY_OPTIONS;
    }

    @Override
    public Object execute(Map props) {
        WorkflowAssignment wfAssignment = (WorkflowAssignment) props.get("workflowAssignment");
        try {
            run(wfAssignment);
        } catch (GoogleApiException | IllegalArgumentException e) {
            // Friendly, expected problem: log the message only, no stack trace.
            LogUtil.error(TAG, null, "[" + PLUGIN_NAME + "] Event not created: " + e.getMessage());
        } catch (Exception e) {
            LogUtil.error(TAG, e, "[" + PLUGIN_NAME + "] Event not created due to an unexpected error.");
        }
        return null;
    }

    private void run(WorkflowAssignment wfAssignment) throws Exception {
        String recordId = wfAssignment == null ? null : wfAssignment.getProcessId();
        if (recordId != null) {
            // The leave record is keyed by the origin process ID (the form's primary key), not the process instance ID.
            WorkflowProcessLink link = ((WorkflowManager) AppUtil.getApplicationContext().getBean("workflowManager"))
                    .getWorkflowProcessLink(recordId);
            if (link != null && link.getOriginProcessId() != null) {
                recordId = link.getOriginProcessId();
            }
        }
        UnaryOperator<String> hash = s -> s == null ? "" : AppUtil.processHashVariable(s, wfAssignment, null, null);

        String keyJson = getPropertyString("serviceAccountKey");
        String calendarId = hash.apply(getPropertyString("calendarId")).trim();
        require(keyJson, "Service account key JSON");
        require(calendarId, "Calendar ID");

        EventDates dates = EventDates.parse(
                hash.apply(getPropertyString("startDate")),
                hash.apply(getPropertyString("endDate")),
                getPropertyString("dateFormat"));
        EventContent content = EventContent.build(
                getPropertyString("titleTemplate"),
                getPropertyString("descriptionTemplate"),
                getPropertyString("halfDaySuffix"),
                hash);

        boolean debug = isChecked(getPropertyString("debugMode"));
        String formDefId = trim(getPropertyString("formDefId"));
        String fieldId = trim(getPropertyString("eventIdField"));
        boolean storeId = !formDefId.isEmpty() && !fieldId.isEmpty() && recordId != null;
        if (formDefId.isEmpty() != fieldId.isEmpty()) {
            LogUtil.warn(TAG, "[" + PLUGIN_NAME + "] Both form definition ID and event ID field must be set to store the event ID. Event ID will not be saved.");
        }

        ServiceAccountKey key = ServiceAccountKey.parse(keyJson);
        GoogleCalendarClient client = new GoogleCalendarClient(debug);

        // Read the stored ID before calling Google, so a read failure never creates a duplicate.
        String existingId = storeId ? LeaveRecordStore.readEventId(formDefId, fieldId, recordId) : null;

        String token = client.fetchAccessToken(key);
        JSONObject event = EventBody.build(content.getSummary(), content.getDescription(),
                dates.startIso(), dates.endExclusiveIso());

        if (existingId != null) {
            // Google keeps a deleted event as "cancelled" and an update would bring it back, so read it first.
            GoogleCalendarClient.ApiResponse existing = client.send(CalendarRequest.get(calendarId, existingId), token);
            if (existing.getStatus() == 404 || existing.getStatus() == 410 || (existing.isSuccess() && existing.isCancelled())) {
                LogUtil.error(TAG, null, "[" + PLUGIN_NAME + "] Stored event ID " + existingId + " was not found in the calendar, so no event was created. "
                        + "Clear the event ID field if a new event is needed.");
                return;
            }
            if (!existing.isSuccess()) {
                throw failure("read", existing, calendarId, key.getClientEmail());
            }
            GoogleCalendarClient.ApiResponse r = client.send(CalendarRequest.update(calendarId, existingId, event), token);
            if (r.isSuccess()) {
                LogUtil.info(TAG, "[" + PLUGIN_NAME + "] Updated Google Calendar event " + existingId + " (" + dates.startIso() + " to " + dates.endInclusiveIso() + ").");
                return;
            }
            if (r.getStatus() == 404 || r.getStatus() == 410) {
                // Stored ID is no longer valid: skip, do not create a new event (as configured).
                LogUtil.error(TAG, null, "[" + PLUGIN_NAME + "] Stored event ID " + existingId + " was not found in the calendar, so no event was created. "
                        + "Clear the event ID field if a new event is needed.");
                return;
            }
            throw failure("update", r, calendarId, key.getClientEmail());
        }

        GoogleCalendarClient.ApiResponse r = client.send(CalendarRequest.create(calendarId, event), token);
        if (!r.isSuccess()) {
            throw failure("create", r, calendarId, key.getClientEmail());
        }
        String newId = r.getEventId();
        LogUtil.info(TAG, "[" + PLUGIN_NAME + "] Created Google Calendar event " + newId + " (" + dates.startIso() + " to " + dates.endInclusiveIso() + ").");

        if (storeId && !newId.isEmpty()) {
            try {
                LeaveRecordStore.writeEventId(formDefId, fieldId, recordId, newId);
            } catch (Exception e) {
                LogUtil.error(TAG, e, "[" + PLUGIN_NAME + "] Event " + newId + " was created, but the event ID could not be saved to form '" + formDefId + "'.");
            }
        }
    }

    private static GoogleApiException failure(String action, GoogleCalendarClient.ApiResponse r, String calendarId, String serviceAccountEmail) {
        switch (r.getStatus()) {
            case 401:
                return new GoogleApiException("Google rejected the access token while trying to " + action + " the event. Check the service account key.");
            case 403:
                return new GoogleApiException("Permission denied for calendar '" + calendarId + "'. Share the calendar with "
                        + serviceAccountEmail + " and give it 'Make changes to events'.");
            case 404:
                return new GoogleApiException("Calendar '" + calendarId + "' was not found. Check the Calendar ID, and share the calendar with "
                        + serviceAccountEmail + " and give it 'Make changes to events'.");
            case 400:
                return new GoogleApiException("Google rejected the event (" + r.getErrorMessage() + "). Check the title and dates.");
            default:
                return new GoogleApiException("Google returned HTTP " + r.getStatus() + " while trying to " + action + " the event: " + r.getErrorMessage());
        }
    }

    private static void require(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " is required. Set it in the tool properties.");
        }
    }

    private static boolean isChecked(String value) {
        return value != null && value.contains("true");
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
