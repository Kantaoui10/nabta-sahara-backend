package ma.nabta.sahara.controller;

import ma.nabta.sahara.dto.chat.ChatRequest;
import ma.nabta.sahara.dto.chat.ChatResponse;
import ma.nabta.sahara.service.AuthService;
import ma.nabta.sahara.service.OllamaChatService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final OllamaChatService chatService;
    private final AuthService authService;

    public ChatController(OllamaChatService chatService, AuthService authService) {
        this.chatService = chatService;
        this.authService = authService;
    }

    @PostMapping
    public ChatResponse chat(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @RequestBody ChatRequest request) {
        Long resolvedId = authService.resolveAuthenticatedUserId(authHeader, userId);
        return chatService.ask(
            request != null ? request.message() : "",
            request != null ? request.context() : null,
            resolvedId
        );
    }
}
