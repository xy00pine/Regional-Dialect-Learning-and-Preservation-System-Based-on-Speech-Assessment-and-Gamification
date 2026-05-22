package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.dto.SolitaireQuizVO;
import com.dialect.dto.SolitaireResultVO;
import com.dialect.service.SolitaireService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/solitaire")
@RequiredArgsConstructor
public class SolitaireController {

    private final SolitaireService solitaireService;

    @GetMapping("/random")
    public Result<SolitaireQuizVO> getRandomQuiz(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false, defaultValue = "henan") String dialect) {
        SolitaireQuizVO quiz = solitaireService.getRandomQuiz(userId, dialect);
        return Result.ok(quiz);
    }

    @PostMapping("/submit")
    public Result<SolitaireResultVO> submit(
            @RequestParam Long userId,
            @RequestParam Long sentenceId,
            @RequestParam String dialect,
            @RequestParam(required = false) MultipartFile audio) throws IOException {
        SolitaireResultVO result = solitaireService.submit(userId, sentenceId, dialect, audio);
        return Result.ok(result);
    }
}
