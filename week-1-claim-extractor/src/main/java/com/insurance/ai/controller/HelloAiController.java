package com.insurance.ai.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai")
public class HelloAiController {

    private final ChatClient chatClient;

    // Notice: ZERO imports from OpenAI or LM Studio here!
    // Spring AI auto-configures ChatClient.Builder from application.yml.
    public HelloAiController(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    @GetMapping("/ask")
    public Map<String, String> ask(@RequestParam String question) {
        String answer = chatClient.prompt()
                .user(question)
                .call()
                .content();

        return Map.of(
                "question", question,
                "answer", answer
        );
    }
}
