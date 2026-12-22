package net.donila.friend.settings;

/** OpenAI-compatible providers. The request still uses the url stored in mcfriend.json. */
public enum AiProvider {
    OLLAMA,
    OPENAI,
    OPENROUTER,
    DEEPSEEK,
    LMSTUDIO,
    COMPATIBLE;

    public String id() {
        return switch (this) {
            case OLLAMA -> "ollama";
            case OPENAI -> "openai";
            case OPENROUTER -> "openrouter";
            case DEEPSEEK -> "deepseek";
            case LMSTUDIO -> "lmstudio";
            case COMPATIBLE -> "compatible";
        };
    }

    /** Null when the player can edit the address. */
    public String fixedUrl() {
        return switch (this) {
            case OPENAI -> "https://api.openai.com/v1/chat/completions";
            case OPENROUTER -> "https://openrouter.ai/api/v1/chat/completions";
            case DEEPSEEK -> "https://api.deepseek.com/chat/completions";
            case OLLAMA, LMSTUDIO, COMPATIBLE -> null;
        };
    }

    public String suggestedUrl() {
        return switch (this) {
            case OLLAMA -> "http://127.0.0.1:11434/v1/chat/completions";
            case LMSTUDIO -> "http://127.0.0.1:1234/v1/chat/completions";
            case OPENAI -> "https://api.openai.com/v1/chat/completions";
            case OPENROUTER -> "https://openrouter.ai/api/v1/chat/completions";
            case DEEPSEEK -> "https://api.deepseek.com/chat/completions";
            case COMPATIBLE -> "http://127.0.0.1:11434/v1/chat/completions";
        };
    }

    /** Null when the player has to name the model. */
    public String suggestedModel() {
        return this == DEEPSEEK ? "deepseek-flash" : null;
    }

    public boolean editsUrl() {
        return fixedUrl() == null;
    }

    public boolean usesKey() {
        return switch (this) {
            case OPENAI, OPENROUTER, DEEPSEEK, COMPATIBLE -> true;
            case OLLAMA, LMSTUDIO -> false;
        };
    }

    public boolean requiresKey() {
        return switch (this) {
            case OPENAI, OPENROUTER, DEEPSEEK -> true;
            case OLLAMA, LMSTUDIO, COMPATIBLE -> false;
        };
    }

    public static AiProvider fromId(String id) {
        if (id == null || id.isEmpty()) return null;
        for (AiProvider provider : values()) {
            if (provider.id().equals(id)) return provider;
        }
        return null;
    }
}
