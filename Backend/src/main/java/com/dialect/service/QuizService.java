package com.dialect.service;

import java.util.List;
import java.util.Map;

/**
 * 模块三：方言趣味练习 Service 接口
 * 题库查询、提交答题、历史记录
 */
public interface QuizService {

    /**
     * 查询题库（可按类型、难度筛选）
     *
     * @param type      level_type，如 词汇翻译/发音判断，可为空
     * @param difficulty 难度 1~3，可为空
     */
    List<Map<String, Object>> listQuiz(String type, Integer difficulty);

    /**
     * 提交答题：判对错、记分、写记录、答对发 1 方言币
     *
     * @param userId        用户ID
     * @param quizId        题目ID
     * @param selectedOption 所选选项 A/B/C/D
     * @param durationMs    答题时长（毫秒），可选
     */
    Map<String, Object> submitAnswer(Long userId, Long quizId, String selectedOption, Integer durationMs);

    /** 查询用户历史答题记录 */
    List<Map<String, Object>> listRecord(Long userId);

    /** 练习场统计：本周排名、累计获胜、最高连胜（可占位） */
    Map<String, Object> getStats(Long userId);

    /** 各玩法最佳分（按 level_type 聚合，供前端入口展示） */
    Map<String, Integer> getBestScores(Long userId);

    /**
     * 随机获取一道题目（极速应答模式）
     *
     * @param type 题目类型，可为空
     */
    Map<String, Object> getRandomQuiz(String type);

    /**
     * 听音辨意：随机获取例句视频并生成选项
     *
     * @param dialect 方言类型，可为空
     */
    Map<String, Object> getListenMeaningQuiz(String dialect);

    /**
     * 提交听音辨意答案
     *
     * @param userId         用户ID
     * @param sentenceId     例句ID
     * @param selectedOption 所选选项 A/B/C/D
     * @param correctOption  正确答案 A/B/C/D
     * @param durationMs     答题时长（毫秒），可选
     */
    Map<String, Object> submitListenMeaningAnswer(Long userId, Long sentenceId, String selectedText, Integer durationMs);
}
