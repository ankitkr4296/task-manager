package app;

import parser.LlmClient;
import java.io.IOException;

record FaultyLlmClient(String reply, boolean throwOnCall) implements LlmClient {
    @Override
    public String send(String prompt) throws IOException {
        if (throwOnCall) {
            throw new IOException("Simulated timeout");
        }
        return reply;
    }
}
