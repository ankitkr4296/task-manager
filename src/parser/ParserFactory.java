package parser;

import exception.ServiceUnavailableException;

public final class ParserFactory {
    public record Strategies(TaskParser parser, BreakdownStrategy breakdown) {}

    private ParserFactory() {}

    public static Strategies fromEnvironment() {
        String key = System.getenv("LLM_API_KEY");
        if (key == null || key.isBlank()) {
            return withClient(prompt -> {
                throw new ServiceUnavailableException("LLM_API_KEY is not set");
            });
        }
        return withClient(new HttpLlmClient(key, System.getenv("LLM_PROVIDER"), System.getenv("LLM_MODEL")));
    }

    public static Strategies withClient(LlmClient client) {
        return new Strategies(new LlmTaskParser(client), new LlmBreakdownStrategy(client));
    }

    public static Strategies offline() {
        return new Strategies(new RuleBasedTaskParser(), new RuleBasedBreakdownStrategy());
    }
}
