package com.dialect.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SolitaireQuizVO {
    private Long sentenceId;
    private String sentenceTitle;
    private String videoUrl;
    private String dialect;
    private Integer bestScore;
    private String dialectDisplay;
    private String variant;
}
