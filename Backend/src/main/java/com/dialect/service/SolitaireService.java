package com.dialect.service;

import com.dialect.dto.SolitaireQuizVO;
import com.dialect.dto.SolitaireResultVO;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface SolitaireService {
    
    SolitaireQuizVO getRandomQuiz(Long userId, String dialect);
    
    SolitaireResultVO submit(Long userId, Long sentenceId, String dialect, MultipartFile audio) throws IOException;
}
