package com.vudinh.careerai.web;

import com.vudinh.careerai.answer.AnswerResponse;
import com.vudinh.careerai.answer.AnswerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class AskController {

    public record AskRequest(@NotBlank @Size(max = AnswerService.MAX_QUESTION_LENGTH) String question) {
    }

    private final AnswerService answerService;

    public AskController(AnswerService answerService) {
        this.answerService = answerService;
    }

    @PostMapping("/api/ask")
    public AnswerResponse ask(@Valid @RequestBody AskRequest request) {
        return answerService.answer(request.question());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    ResponseEntity<Map<String, String>> badRequest(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("error",
                "question must be non-blank and at most " + AnswerService.MAX_QUESTION_LENGTH + " characters"));
    }
}
