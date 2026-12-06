package com.oliver.lithotheca.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LithothecaProfileClientTest {
    private static final String ACCESS_CODE = "abc12300000000000000000000000000";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final HttpClient CLIENT = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void encodesVersionAndUnwrapsUtf8Profile() throws IOException {
        AtomicReference<String> query = new AtomicReference<>();
        URI endpoint = serve(exchange -> {
            query.set(exchange.getRequestURI().getRawQuery());
            reply(exchange, 200, "{\"profile\":{\"label\":\"Décor\"}}");
        });

        Optional<String> result = LithothecaProfileClient.findByMod(CLIENT, endpoint, TIMEOUT,
                "example_mod", "1.0+β &x=1").join();

        assertEquals(Optional.of("{\"label\":\"Décor\"}"), result);
        assertEquals("modId=example_mod&modVersion=1.0%2B%CE%B2+%26x%3D1", query.get());
    }

    @Test
    void missingCodeReturnsEmpty() throws IOException {
        AtomicReference<String> query = new AtomicReference<>();
        URI endpoint = serve(exchange -> {
            query.set(exchange.getRequestURI().getRawQuery());
            reply(exchange, 404, "{}");
        });

        assertEquals(Optional.empty(), LithothecaProfileClient.findByCode(CLIENT, endpoint, TIMEOUT, ACCESS_CODE).join());
        assertEquals("code=" + ACCESS_CODE, query.get());
    }

    @Test
    void redirectReturnsHttpError() throws IOException {
        URI endpoint = serve(exchange -> {
            exchange.getResponseHeaders().set("Location", "/followed");
            reply(exchange, 302, "");
        });

        CompletionException failure = assertThrows(CompletionException.class,
                () -> LithothecaProfileClient.findByCode(CLIENT, endpoint, TIMEOUT, ACCESS_CODE).join());
        assertEquals("Profile lookup returned HTTP 302", failure.getCause().getMessage());
    }

    @Test
    void malformedJsonIsRejected() throws IOException {
        URI endpoint = serve(exchange -> reply(exchange, 200, "{profile:{}}"));

        CompletionException failure = assertThrows(CompletionException.class,
                () -> LithothecaProfileClient.findByCode(CLIENT, endpoint, TIMEOUT, ACCESS_CODE).join());
        assertEquals("Invalid profile response", failure.getCause().getMessage());
    }

    @Test
    void oversizedStreamingBodyIsRejected() throws IOException {
        URI endpoint = serve(exchange -> {
            exchange.sendResponseHeaders(200, 0);
            try (var body = exchange.getResponseBody()) {
                byte[] chunk = new byte[64 * 1024];
                for (int i = 0; i < 129; i++) {
                    body.write(chunk);
                }
            }
        });

        CompletionException failure = assertThrows(CompletionException.class,
                () -> LithothecaProfileClient.findByCode(CLIENT, endpoint, TIMEOUT, ACCESS_CODE).join());
        assertEquals("Profile response is too large", failure.getCause().getMessage());
    }

    @Test
    void timeoutCoversBodyAsWellAsResponseHeaders() throws IOException {
        CountDownLatch releaseServer = new CountDownLatch(1);
        URI endpoint = serve(exchange -> {
            exchange.sendResponseHeaders(200, 0);
            try (var body = exchange.getResponseBody()) {
                body.write('{');
                body.flush();
                releaseServer.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException interruption) {
                Thread.currentThread().interrupt();
            }
        });

        try {
            CompletionException failure = assertThrows(CompletionException.class, () -> LithothecaProfileClient
                    .findByCode(CLIENT, endpoint, Duration.ofSeconds(2), ACCESS_CODE).join());
            assertInstanceOf(TimeoutException.class, failure.getCause());
        } finally {
            releaseServer.countDown();
        }
    }

    private URI serve(HttpHandler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/lithotheca/profiles", handler);
        server.start();
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/lithotheca/profiles");
    }

    private static void reply(HttpExchange exchange, int status, String text) throws IOException {
        byte[] content = text.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, content.length);
        try (var body = exchange.getResponseBody()) {
            body.write(content);
        }
    }
}
