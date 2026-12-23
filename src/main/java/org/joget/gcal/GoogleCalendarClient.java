package org.joget.gcal;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.net.URLEncoder;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.joget.commons.util.LogUtil;
import org.json.JSONObject;

/**
 * Minimal Google client: service account token exchange and Calendar v3 event calls over HTTPS.
 * Never logs the key, the JWT, the access token or event contents; debug mode logs only URL and status.
 */
public class GoogleCalendarClient {

    private static final String TAG = GoogleCalendarClient.class.getName();
    private static final String JWT_BEARER_GRANT = "urn:ietf:params:oauth:grant-type:jwt-bearer";

    /** How long to wait for each reply from Google, so a stalled connection cannot hold up the process. */
    private static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(20);

    private final HttpClient http;
    private final boolean debug;
    private final Duration responseTimeout;

    public GoogleCalendarClient(boolean debug) {
        this(debug, RESPONSE_TIMEOUT);
    }

    GoogleCalendarClient(boolean debug, Duration responseTimeout) {
        this.debug = debug;
        this.responseTimeout = responseTimeout;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    }

    /** Exchanges a signed service account JWT for a short-lived access token. */
    public String fetchAccessToken(ServiceAccountKey key) throws GoogleApiException {
        String assertion;
        try {
            assertion = JwtBuilder.build(key, System.currentTimeMillis() / 1000L);
        } catch (GeneralSecurityException e) {
            throw new GoogleApiException("Could not sign the token request with the service account private key. Check that the key JSON is complete and unchanged.");
        }

        String form = "grant_type=" + encode(JWT_BEARER_GRANT) + "&assertion=" + encode(assertion);
        HttpRequest request = HttpRequest.newBuilder(URI.create(key.getTokenUri()))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = send(request);

        if (response.statusCode() != 200) {
            throw new GoogleApiException("Google rejected the service account key (HTTP " + response.statusCode() + ", "
                    + describeError(response.body()) + "). Check that the key is current and the service account is not disabled.");
        }
        String token = parseJson(response.body()).optString("access_token", "");
        if (token.isEmpty()) {
            throw new GoogleApiException("Google's token response did not contain an access token.");
        }
        return token;
    }

    /** Sends a Calendar events request with the given access token. */
    public ApiResponse send(CalendarRequest calendarRequest, String accessToken) throws GoogleApiException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(calendarRequest.getUrl()))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json; charset=UTF-8")
                .method(calendarRequest.getMethod(), BodyPublishers.ofString(calendarRequest.getBody(), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = send(request);
        return new ApiResponse(response.statusCode(), response.body());
    }

    private HttpResponse<String> send(HttpRequest request) throws GoogleApiException {
        // Waiting on the future limits the whole reply; HttpRequest.timeout() would stop counting at the headers.
        CompletableFuture<HttpResponse<String>> pending =
                http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        try {
            HttpResponse<String> response = pending.get(responseTimeout.toMillis(), TimeUnit.MILLISECONDS);
            if (debug) {
                LogUtil.info(TAG, "[Google Calendar Event Tool] " + request.method() + " " + request.uri() + " -> HTTP " + response.statusCode());
            }
            return response;
        } catch (TimeoutException e) {
            pending.cancel(true);
            throw new GoogleApiException("Google did not reply within " + responseTimeout.toSeconds()
                    + " seconds. Check the calendar before retrying, because the change may still have been made.");
        } catch (ExecutionException e) {
            throw new GoogleApiException("Could not reach Google (" + e.getCause().getClass().getSimpleName() + "). Check the server's outbound internet access.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GoogleApiException("The request to Google was interrupted.");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static JSONObject parseJson(String body) throws GoogleApiException {
        try {
            return new JSONObject(body);
        } catch (RuntimeException e) {
            throw new GoogleApiException("Google returned a response that is not JSON.");
        }
    }

    /** Short, non-sensitive description of a Google error body. */
    static String describeError(String body) {
        try {
            JSONObject object = new JSONObject(body);
            Object error = object.opt("error");
            String message;
            if (error instanceof JSONObject) {
                message = ((JSONObject) error).optString("message", "");
            } else {
                message = object.optString("error", "");
                if (object.has("error_description")) {
                    message = message + ": " + object.optString("error_description", "");
                }
            }
            return truncate(message.isEmpty() ? "no details" : message);
        } catch (RuntimeException e) {
            return "no details";
        }
    }

    private static String truncate(String value) {
        return value.length() > 300 ? value.substring(0, 300) + "..." : value;
    }

    /** Result of a Calendar API call. */
    public static final class ApiResponse {

        private final int status;
        private final String body;

        ApiResponse(int status, String body) {
            this.status = status;
            this.body = body == null ? "" : body;
        }

        public int getStatus() {
            return status;
        }

        public boolean isSuccess() {
            return status >= 200 && status < 300;
        }

        /** True when Google still returns the event but it is marked deleted (status "cancelled"). */
        public boolean isCancelled() {
            try {
                return "cancelled".equals(new JSONObject(body).optString("status", ""));
            } catch (RuntimeException e) {
                return false;
            }
        }

        /** The "id" of the event in a successful response, or empty. */
        public String getEventId() {
            try {
                return new JSONObject(body).optString("id", "");
            } catch (RuntimeException e) {
                return "";
            }
        }

        public String getErrorMessage() {
            return describeError(body);
        }
    }
}
