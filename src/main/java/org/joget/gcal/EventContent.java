package org.joget.gcal;

import java.util.function.UnaryOperator;

/** Builds the event title (with optional half-day suffix) and description from templates. */
public final class EventContent {

    private final String summary;
    private final String description;

    private EventContent(String summary, String description) {
        this.summary = summary;
        this.description = description;
    }

    /**
     * @param titleTemplate       title template, hash variables allowed
     * @param descriptionTemplate optional description template, hash variables allowed
     * @param suffix              optional suffix such as "(AM)", appended to the title with a space
     * @param hash                processes hash variables in a template (e.g. AppUtil.processHashVariable)
     */
    public static EventContent build(String titleTemplate, String descriptionTemplate, String suffix, UnaryOperator<String> hash) {
        String title = clean(hash.apply(nz(titleTemplate)));
        if (title.isEmpty()) {
            throw new IllegalArgumentException("Event title is empty after processing hash variables. Check the Event title property.");
        }
        String description = clean(hash.apply(nz(descriptionTemplate)));
        String extra = clean(hash.apply(nz(suffix)));
        String summary = extra.isEmpty() ? title : title + " " + extra;
        return new EventContent(summary, description);
    }

    public String getSummary() {
        return summary;
    }

    /** Empty string when no description is configured. */
    public String getDescription() {
        return description;
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
