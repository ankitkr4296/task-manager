package parser;

import exception.BadGatewayException;
import java.io.IOException;

final class ModelReply {
    private ModelReply() {}

    static String send(LlmClient client, String prompt) {
        try {
            return client.send(prompt);
        } catch (IOException | IllegalArgumentException exception) {
            throw new BadGatewayException("The model request failed");
        }
    }
}
