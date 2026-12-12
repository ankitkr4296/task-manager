package repository;

import api.ApiResponse;
import exception.ConflictException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class IdempotencyStore {
    private static final IdempotencyStore INSTANCE = new IdempotencyStore();
    private final Map<String, Entry> entries = new HashMap<>();

    private record Entry(Object fingerprint, ApiResponse response) {}

    private IdempotencyStore() {}
    public static IdempotencyStore getInstance() { return INSTANCE; }

    public ApiResponse execute(String key, Object fingerprint, Supplier<ApiResponse> operation) {
        if (key == null) {
            return operation.get();
        }
        synchronized (entries) {
            Entry previous = entries.get(key);
            if (previous != null) {
                if (!previous.fingerprint().equals(fingerprint)) {
                    throw new ConflictException("Idempotency key was used for a different request");
                }
                return previous.response();
            }
            ApiResponse response = operation.get();
            if (response.getStatus() >= 200 && response.getStatus() < 300) {
                entries.put(key, new Entry(fingerprint, response));
            }
            return response;
        }
    }
}
