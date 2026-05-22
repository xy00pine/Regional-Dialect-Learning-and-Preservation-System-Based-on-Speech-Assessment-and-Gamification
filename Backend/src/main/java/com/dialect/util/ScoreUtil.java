package com.dialect.util;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 评分工具类（兼容旧代码）
 * <p>
 * 为避免重复维护两套评分规则，本工具内部直接复用
 * {@link com.dialect.util.PronunciationScoreUtil} 的实现。
 */
public final class ScoreUtil {

    private ScoreUtil() {
    }

    /**
     * 模拟生成本次发音评分结果。
     * 已移除模拟评分功能。
     */
    public static ScoreResult evaluate() {
        return new ScoreResult(0, "评测功能暂不可用", 0, false);
    }

    @Getter
    @AllArgsConstructor
    public static class ScoreResult {
        private final int score;
        private final String feedback;
        private final int coinEarned;
        private final boolean passed;
    }
}
