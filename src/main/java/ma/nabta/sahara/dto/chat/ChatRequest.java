package ma.nabta.sahara.dto.chat;

import java.util.Map;

public record ChatRequest(
    String message,
    Map<String, Object> context
) {}
