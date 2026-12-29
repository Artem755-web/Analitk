
package com.example.Analitik.agent.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent/models")
public class AiModelController {

    // Отримання списку доступних AI-моделей
    @GetMapping
    public ResponseEntity<List<AiModelResponse>> getAvailableModels() {

        List<AiModelResponse> models = List.of(
                new AiModelResponse(
                        "SMART",
                        "CHATGPT",
                        "OpenAI",
                        "Поглиблений фінансовий аналіз, складні розрахунки та рекомендації"
                ),
                new AiModelResponse(
                        "FAST",
                        "GEMINI",
                        "Google Gemini",
                        "Швидкі відповіді та повсякденні фінансові запитання"
                )
        );

        return ResponseEntity.ok(models);
    }

    // Отримання інформації про конкретний режим
    @GetMapping("/{mode}")
    public ResponseEntity<AiModelResponse> getModel(
            @PathVariable String mode
    ) {
        AiModelResponse model = switch (mode.toUpperCase()) {
            case "SMART" -> new AiModelResponse(
                    "SMART",
                    "CHATGPT",
                    "OpenAI",
                    "Поглиблений фінансовий аналіз"
            );

            case "FAST" -> new AiModelResponse(
                    "FAST",
                    "GEMINI",
                    "Google Gemini",
                    "Швидкі фінансові відповіді"
            );

            default -> null;
        };

        if (model == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(model);
    }

    public record AiModelResponse(
            String mode,
            String model,
            String provider,
            String description
    ) {}
}
