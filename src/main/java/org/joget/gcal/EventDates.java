package org.joget.gcal;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

/**
 * Parses the leave start/end dates and converts them to Google all-day event dates.
 * Google's end date is exclusive, so the end is the last leave day + 1.
 */
public final class EventDates {

    private final LocalDate start;
    private final LocalDate endInclusive;

    private EventDates(LocalDate start, LocalDate endInclusive) {
        this.start = start;
        this.endInclusive = endInclusive;
    }

    public static EventDates parse(String startText, String endText, String pattern) {
        String format = trim(pattern);
        if (format.isEmpty()) {
            throw new IllegalArgumentException("Date format is required (e.g. yyyy-MM-dd or dd/MM/yyyy).");
        }
        DateTimeFormatter formatter;
        try {
            // STRICT rejects impossible dates such as 2026-02-30 (SMART would silently clamp them).
            // Strict mode needs 'uuuu' for the year, so 'yyyy' is mapped to it.
            formatter = DateTimeFormatter.ofPattern(format.replace("yyyy", "uuuu"), Locale.ENGLISH)
                    .withResolverStyle(ResolverStyle.STRICT);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid date format '" + format + "'. Use a Java date pattern such as yyyy-MM-dd or dd/MM/yyyy.");
        }

        String startValue = trim(startText);
        String endValue = trim(endText);
        if (startValue.isEmpty()) {
            throw new IllegalArgumentException("Start date is empty. Check the Start date property and its hash variable.");
        }
        if (endValue.isEmpty()) {
            throw new IllegalArgumentException("End date is empty. Check the End date property and its hash variable.");
        }

        LocalDate start = parseDate(startValue, formatter, format, "Start");
        LocalDate end = parseDate(endValue, formatter, format, "End");
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("End date " + end + " is before start date " + start + ".");
        }
        return new EventDates(start, end);
    }

    private static LocalDate parseDate(String value, DateTimeFormatter formatter, String format, String label) {
        try {
            return LocalDate.parse(value, formatter);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(label + " date '" + value + "' does not match the date format '" + format + "'.");
        }
    }

    /** Inclusive first day in ISO format (yyyy-MM-dd). */
    public String startIso() {
        return start.toString();
    }

    /** Last leave day in ISO format (yyyy-MM-dd). */
    public String endInclusiveIso() {
        return endInclusive.toString();
    }

    /** Google's exclusive end date in ISO format: last leave day + 1. */
    public String endExclusiveIso() {
        return endInclusive.plusDays(1).toString();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
