package org.joget.gcal;

import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.KeyPairGenerator;
import java.time.Duration;
import org.junit.Test;

/** A stalled reply must end with an error instead of holding up the process. */
public class ResponseTimeoutTest {

    @Test
    public void givesUpWhenNoReplyArrives() throws Exception {
        assertTimesOut(false);
    }

    @Test
    public void givesUpWhenTheReplyStopsHalfway() throws Exception {
        assertTimesOut(true);
    }

    private static void assertTimesOut(boolean sendHeaders) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> {
            if (sendHeaders) {
                exchange.sendResponseHeaders(200, 100);
                exchange.getResponseBody().write('{');
                exchange.getResponseBody().flush();
            }
            // never finish the reply
        });
        server.start();
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            ServiceAccountKey key = new ServiceAccountKey("bot@example.com", generator.generateKeyPair().getPrivate(),
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/token");
            GoogleCalendarClient client = new GoogleCalendarClient(false, Duration.ofSeconds(1));
            GoogleApiException e = assertThrows(GoogleApiException.class, () -> client.fetchAccessToken(key));
            assertTrue(e.getMessage(), e.getMessage().contains("did not reply within 1 seconds"));
        } finally {
            server.stop(0);
        }
    }
}
