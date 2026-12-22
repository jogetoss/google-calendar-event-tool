package org.joget.gcal;

/** A failure talking to Google, with a message that is safe to show in the Joget log. */
public class GoogleApiException extends Exception {

    public GoogleApiException(String message) {
        super(message);
    }
}
