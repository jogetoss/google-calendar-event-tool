package org.joget.gcal;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;
import org.json.JSONObject;
import org.junit.BeforeClass;
import org.junit.Test;

public class JwtBuilderTest {

    private static KeyPair keyPair;

    @BeforeClass
    public static void generateKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    private static ServiceAccountKey key(PrivateKey privateKey) {
        return new ServiceAccountKey("leave-bot@test-project.iam.gserviceaccount.com", privateKey, ServiceAccountKey.DEFAULT_TOKEN_URI);
    }

    @Test
    public void jwtHasHeaderAndClaimsAsGoogleExpects() throws Exception {
        long now = 1_700_000_000L;
        String jwt = JwtBuilder.build(key(keyPair.getPrivate()), now);
        String[] parts = jwt.split("\\.");
        assertEquals(3, parts.length);

        JSONObject header = new JSONObject(decode(parts[0]));
        assertEquals("RS256", header.getString("alg"));
        assertEquals("JWT", header.getString("typ"));

        JSONObject claims = new JSONObject(decode(parts[1]));
        assertEquals("leave-bot@test-project.iam.gserviceaccount.com", claims.getString("iss"));
        assertEquals(JwtBuilder.CALENDAR_SCOPE, claims.getString("scope"));
        assertEquals("https://oauth2.googleapis.com/token", claims.getString("aud"));
        assertEquals(now, claims.getLong("iat"));
        assertEquals(now + 3600, claims.getLong("exp"));
    }

    @Test
    public void signatureVerifiesWithPublicKey() throws Exception {
        String jwt = JwtBuilder.build(key(keyPair.getPrivate()), 1_700_000_000L);
        int lastDot = jwt.lastIndexOf('.');
        String signingInput = jwt.substring(0, lastDot);
        byte[] signature = Base64.getUrlDecoder().decode(jwt.substring(lastDot + 1));

        assertTrue(verify(keyPair.getPublic(), signingInput, signature));
    }

    @Test
    public void tamperedPayloadFailsVerification() throws Exception {
        String jwt = JwtBuilder.build(key(keyPair.getPrivate()), 1_700_000_000L);
        String[] parts = jwt.split("\\.");
        String tamperedClaims = Base64.getUrlEncoder().withoutPadding().encodeToString(
                new JSONObject().put("iss", "attacker@example.com").toString().getBytes(StandardCharsets.UTF_8));
        String signingInput = parts[0] + "." + tamperedClaims;
        byte[] signature = Base64.getUrlDecoder().decode(parts[2]);

        assertTrue(!verify(keyPair.getPublic(), signingInput, signature));
    }

    @Test
    public void parsesKeyJsonAndSignsWithIt() throws Exception {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        String json = new JSONObject()
                .put("type", "service_account")
                .put("client_email", "leave-bot@test-project.iam.gserviceaccount.com")
                .put("private_key", pem)
                .toString();

        ServiceAccountKey parsed = ServiceAccountKey.parse(json);
        assertEquals("leave-bot@test-project.iam.gserviceaccount.com", parsed.getClientEmail());
        assertEquals("https://oauth2.googleapis.com/token", parsed.getTokenUri());

        String jwt = JwtBuilder.build(parsed, 1_700_000_000L);
        int lastDot = jwt.lastIndexOf('.');
        assertTrue(verify(keyPair.getPublic(), jwt.substring(0, lastDot),
                Base64.getUrlDecoder().decode(jwt.substring(lastDot + 1))));
    }

    @Test
    public void rejectsKeyJsonMissingFields() {
        try {
            ServiceAccountKey.parse("{\"type\":\"service_account\"}");
            org.junit.Assert.fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("missing client_email or private_key"));
        }
    }

    @Test
    public void rejectsInvalidPrivateKeyWithoutEchoingIt() {
        try {
            ServiceAccountKey.parse("{\"client_email\":\"a@b.c\",\"private_key\":\"-----BEGIN PRIVATE KEY-----\\nnotakey\\n-----END PRIVATE KEY-----\"}");
            org.junit.Assert.fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("not a valid PKCS#8 RSA key"));
            assertTrue(!e.getMessage().contains("notakey"));
        }
    }

    private static String decode(String part) {
        return new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8);
    }

    private static boolean verify(PublicKey publicKey, String signingInput, byte[] signature) throws Exception {
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        return verifier.verify(signature);
    }
}
