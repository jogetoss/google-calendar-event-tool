package org.joget.gcal;

import org.joget.apps.app.model.AppDefinition;
import org.joget.apps.app.service.AppService;
import org.joget.apps.app.service.AppUtil;
import org.joget.apps.form.dao.FormDataDao;
import org.joget.apps.form.model.FormRow;
import org.joget.apps.form.model.FormRowSet;

/** Reads and writes the Google event ID in a field of the process record's form. */
final class LeaveRecordStore {

    private LeaveRecordStore() {
    }

    /** Returns the stored event ID, or null when the record or field is empty. */
    static String readEventId(String formDefId, String fieldId, String recordId) {
        FormDataDao formDataDao = (FormDataDao) AppUtil.getApplicationContext().getBean("formDataDao");
        String tableName = tableName(formDefId);
        FormRow row = formDataDao.load(formDefId, tableName, recordId);
        if (row == null) {
            return null;
        }
        String value = row.getProperty(fieldId);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    static void writeEventId(String formDefId, String fieldId, String recordId, String eventId) {
        FormDataDao formDataDao = (FormDataDao) AppUtil.getApplicationContext().getBean("formDataDao");
        String tableName = tableName(formDefId);
        // Save the loaded record, not a new row: a new row would clear the record's created and modified details.
        FormRow row = formDataDao.load(formDefId, tableName, recordId);
        if (row == null) {
            row = new FormRow();
            row.setId(recordId);
        }
        row.setProperty(fieldId, eventId);
        FormRowSet rows = new FormRowSet();
        rows.add(row);
        formDataDao.saveOrUpdate(formDefId, tableName, rows);
    }

    private static String tableName(String formDefId) {
        AppDefinition appDefinition = AppUtil.getCurrentAppDefinition();
        AppService appService = (AppService) AppUtil.getApplicationContext().getBean("appService");
        return appService.getFormTableName(appDefinition, formDefId);
    }
}
