package app;

import parser.LlmClient;
import java.util.concurrent.atomic.AtomicInteger;

final class FakeLlmClient implements LlmClient {
    private final String reply;
    private final AtomicInteger calls = new AtomicInteger();
    private volatile String lastPrompt;

    FakeLlmClient(String reply) {
        this.reply = reply;
    }

    @Override
    public String send(String prompt) {
        lastPrompt = prompt;
        calls.incrementAndGet();
        return reply;
    }

    int calls() { return calls.get(); }
    String lastPrompt() { return lastPrompt; }
}
