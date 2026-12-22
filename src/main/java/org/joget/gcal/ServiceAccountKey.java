package org.joget.gcal;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import org.json.JSONObject;

/**
 * The parts of a Google service account JSON key that the tool needs.
 * The private key is never logged or included in exception messages.
 */
public final class ServiceAccountKey {

    public static final String DEFAULT_TOKEN_URI = "https://oauth2.googleapis.com/token";

    private final String clientEmail;
    private final PrivateKey privateKey;
    private final String tokenUri;

    public ServiceAccountKey(String clientEmail, PrivateKey privateKey, String tokenUri) {
        this.clientEmail = clientEmail;
        this.privateKey = privateKey;
        this.tokenUri = tokenUri;
    }

    /** Parses the full key file JSON as downloaded from Google Cloud. */
    public static ServiceAccountKey parse(String json) {
        JSONObject object;
        try {
            object = new JSONObject(json.trim());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Service account key is not valid JSON. Paste the whole key file exactly as downloaded from Google Cloud.");
        }
        String email = object.optString("client_email", "").trim();
        String pem = object.optString("private_key", "");
        if (email.isEmpty() || pem.isEmpty()) {
            throw new IllegalArgumentException("Service account key is missing client_email or private_key. Use the JSON key file, not another credential type.");
        }
        String tokenUri = object.optString("token_uri", "").trim();
        if (tokenUri.isEmpty()) {
            tokenUri = DEFAULT_TOKEN_URI;
        }
        return new ServiceAccountKey(email, parsePrivateKey(pem), tokenUri);
    }

    static PrivateKey parsePrivateKey(String pem) {
        String base64 = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        try {
            byte[] der = Base64.getDecoder().decode(base64);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalArgumentException("private_key in the service account key is not a valid PKCS#8 RSA key.");
        }
    }

    public String getClientEmail() {
        return clientEmail;
    }

    public PrivateKey getPrivateKey() {
        return privateKey;
    }

    public String getTokenUri() {
        return tokenUri;
    }
}
