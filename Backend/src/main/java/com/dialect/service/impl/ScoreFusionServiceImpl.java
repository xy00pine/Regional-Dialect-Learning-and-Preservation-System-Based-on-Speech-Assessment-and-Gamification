package com.dialect.service.impl;

import com.dialect.service.ScoreFusionService;
import com.dialect.util.DoubaoClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

// 评分融合服务 - 声学门控 + 四维加权融合 + 等级判定
@Slf4j
@Service
public class ScoreFusionServiceImpl implements ScoreFusionService {

    @Override
    public int fuseScores(int acousticScore, int textAccuracy, DoubaoClient.SemanticResult semanticResult) {
        return fuseScoresWithFluency(acousticScore, textAccuracy, semanticResult, 0);
    }

    // 声学门控融合：声学分数低时压制对字/语义的权重，避免声学差但文字碰巧对上得高分
    @Override
    public int fuseScoresWithFluency(int acousticScore, int textAccuracy, DoubaoClient.SemanticResult semanticResult, int fluencyScore) {
        double acousticGate = calculateAcousticGate(acousticScore);

        // 对字和语义分数经过声学门控
        double gatedTextAccuracy = textAccuracy * acousticGate;
        double gatedSemanticScore = semanticResult.score * acousticGate;

        double baseScore;
        if (fluencyScore > 0) {
            // 有流利度时：声学45% + 对字20% + 语义10% + 流利度25%
            baseScore = acousticScore * 0.45
                    + gatedTextAccuracy * 0.20
                    + gatedSemanticScore * 0.10
                    + fluencyScore * 0.25;
        } else {
            // 无流利度时：声学55% + 对字25% + 语义15%
            baseScore = acousticScore * 0.55
                    + gatedTextAccuracy * 0.25
                    + gatedSemanticScore * 0.15;
        }

        // 使用了方言词汇额外加分
        if (semanticResult.isDialectWord) {
            baseScore += 3 * acousticGate;
        }

        log.debug("声学门控融合: 声学={}, 对字={}→{}, 语义={}→{}, 流利度={}, 门控系数={}, 综合={}",
                acousticScore, textAccuracy, (int) gatedTextAccuracy,
                semanticResult.score, (int) gatedSemanticScore,
                fluencyScore, String.format("%.2f", acousticGate), (int) baseScore);

        return Math.max(5, Math.min(100, (int) Math.round(baseScore)));
    }

    // 等级判定：综合分+流利度+MFCC三维度联合判断
    @Override
    public String determineGrade(int score, int fluencyScore, int mfccScore, int f0Score) {
        if (score >= 85 && fluencyScore >= 60 && mfccScore >= 65) return "A";
        if (score >= 85 && (fluencyScore < 50 || mfccScore < 55)) return "B";
        if (score >= 70 && fluencyScore >= 45 && mfccScore >= 50) return "B";
        if (score >= 70 && (fluencyScore < 35 || mfccScore < 40)) return "C";
        if (score >= 55 && fluencyScore >= 30 && mfccScore >= 35) return "C";
        if (score >= 55) return "C";
        if (score >= 40 && fluencyScore >= 25) return "C";
        return "D";
    }

    // 声学门控函数：声学分<40时门控0.3，40-60线性过渡，>=60全开
    private double calculateAcousticGate(int acousticScore) {
        if (acousticScore < 40) {
            return 0.3;
        } else if (acousticScore < 60) {
            return 0.3 + (acousticScore - 40) * 0.035;
        } else {
            return 1.0;
        }
    }
}
