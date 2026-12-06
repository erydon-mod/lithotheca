package com.oliver.lithotheca.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

public final class LithothecaProfileClient {
    private static final URI ENDPOINT = URI.create("https://www.erydon.co.uk/api/lithotheca/profiles");
    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final int MAX_RESPONSE_BYTES = 8 * 1024 * 1024;
    private static final Pattern MOD_ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}");
    private static final Pattern ACCESS_CODE = Pattern.compile("[a-f0-9]{32}");
    private static final TypeAdapter<JsonElement> JSON = new Gson().getAdapter(JsonElement.class);

    private LithothecaProfileClient() {
    }

    public static CompletableFuture<Optional<String>> findByMod(String modId, String modVersion) {
        return findByMod(ProductionClient.CLIENT, ENDPOINT, TIMEOUT, modId, modVersion);
    }

    public static CompletableFuture<Optional<String>> findByCode(String code) {
        return findByCode(ProductionClient.CLIENT, ENDPOINT, TIMEOUT, code);
    }

    static CompletableFuture<Optional<String>> findByMod(HttpClient client, URI endpoint, Duration timeout,
                                                          String modId, String modVersion) {
        if (modId == null || !MOD_ID.matcher(modId).matches() || modVersion == null || modVersion.isBlank()
                || modVersion.length() > 128 || modVersion.chars().anyMatch(Character::isISOControl)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Invalid mod ID or version"));
        }
        return lookup(client, endpoint, timeout, "modId=" + encode(modId) + "&modVersion=" + encode(modVersion));
    }

    static CompletableFuture<Optional<String>> findByCode(HttpClient client, URI endpoint, Duration timeout,
                                                           String code) {
        if (code == null || !ACCESS_CODE.matcher(code).matches()) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Invalid profile code"));
        }
        return lookup(client, endpoint, timeout, "code=" + encode(code));
    }

    private static CompletableFuture<Optional<String>> lookup(HttpClient client, URI endpoint, Duration timeout,
                                                               String query) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint + "?" + query))
                .timeout(timeout)
                .header("Accept", "application/json")
                .GET()
                .build();
        CompletableFuture<HttpResponse<byte[]>> response = client.sendAsync(request, info -> info.statusCode() == 200
                ? new BoundedBody() : HttpResponse.BodySubscribers.replacing(new byte[0]));
        CompletableFuture<Optional<String>> result = response.thenApply(LithothecaProfileClient::readProfile)
                .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS);
        result.whenComplete((profile, error) -> {
            if (error instanceof TimeoutException || result.isCancelled()) {
                response.cancel(true);
            }
        });
        return result;
    }

    private static Optional<String> readProfile(HttpResponse<byte[]> response) {
        if (response.statusCode() == 404) {
            return Optional.empty();
        }
        if (response.statusCode() != 200) {
            throw new CompletionException(new IOException("Profile lookup returned HTTP " + response.statusCode()));
        }
        try {
            String content = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(response.body())).toString();
            try (JsonReader reader = new JsonReader(new StringReader(content))) {
                JsonElement body = JSON.read(reader);
                if (!(body instanceof JsonObject object) || reader.peek() != JsonToken.END_DOCUMENT
                        || !(object.get("profile") instanceof JsonObject profile)) {
                    throw new IOException("Missing profile object");
                }
                return Optional.of(profile.toString());
            }
        } catch (IOException | IllegalStateException invalid) {
            throw new CompletionException(new IOException("Invalid profile response", invalid));
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static final class ProductionClient {
        private static final HttpClient CLIENT = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    private static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final HttpResponse.BodySubscriber<byte[]> delegate = HttpResponse.BodySubscribers.ofByteArray();
        private Flow.Subscription subscription;
        private int remaining = MAX_RESPONSE_BYTES;

        @Override
        public CompletionStage<byte[]> getBody() {
            return delegate.getBody();
        }

        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            this.subscription = subscription;
            delegate.onSubscribe(subscription);
        }

        @Override
        public void onNext(List<ByteBuffer> buffers) {
            for (ByteBuffer buffer : buffers) {
                int length = buffer.remaining();
                if (length > remaining) {
                    subscription.cancel();
                    delegate.onError(new IOException("Profile response is too large"));
                    return;
                }
                remaining -= length;
            }
            delegate.onNext(buffers);
        }

        @Override
        public void onError(Throwable failure) {
            delegate.onError(failure);
        }

        @Override
        public void onComplete() {
            delegate.onComplete();
        }
    }
}
