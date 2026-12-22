package org.joget.gcal;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.util.Base64;
import org.json.JSONObject;

/** Builds the RS256-signed JWT assertion used for the service account OAuth2 flow. */
public final class JwtBuilder {

    public static final String CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events";
    static final long LIFETIME_SECONDS = 3600L;

    private JwtBuilder() {
    }

    public static String build(ServiceAccountKey key, long nowEpochSeconds) throws GeneralSecurityException {
        JSONObject header = new JSONObject()
                .put("alg", "RS256")
                .put("typ", "JWT");
        JSONObject claims = new JSONObject()
                .put("iss", key.getClientEmail())
                .put("scope", CALENDAR_SCOPE)
                .put("aud", key.getTokenUri())
                .put("iat", nowEpochSeconds)
                .put("exp", nowEpochSeconds + LIFETIME_SECONDS);

        String signingInput = base64Url(header.toString()) + "." + base64Url(claims.toString());

        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(key.getPrivateKey());
        signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        return signingInput + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature.sign());
    }

    private static String base64Url(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
