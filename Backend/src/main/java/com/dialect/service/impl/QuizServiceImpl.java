package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.entity.DialectSentence;
import com.dialect.entity.Quiz;
import com.dialect.entity.QuizRecord;
import com.dialect.entity.User;
import com.dialect.mapper.DialectSentenceMapper;
import com.dialect.mapper.QuizMapper;
import com.dialect.mapper.QuizRecordMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.service.DailyTaskService;
import com.dialect.service.QuizService;
import com.dialect.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuizServiceImpl implements QuizService {

    private final QuizMapper quizMapper;
    private final QuizRecordMapper recordMapper;
    private final UserMapper userMapper;
    private final DialectSentenceMapper sentenceMapper;
    private final UserService userService;
    private final DailyTaskService dailyTaskService;
    
    private static final String COS_BASE_URL = "https://sucai-1300044020.cos.ap-beijing.myqcloud.com/毕设方言素材/";
    
    private static final Map<String, String> VARIANT_VIDEO_PATH_MAP = new HashMap<>();
    private static final Map<String, String> DIALECT_VIDEO_PATH_MAP = new HashMap<>();
    static {
        VARIANT_VIDEO_PATH_MAP.put("henan_luoyang", "河南话/河南洛阳老城区/河南洛阳老城区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("henan_kaifeng", "河南话/河南开封鼓楼区/河南开封鼓楼区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("henan_zhengzhou", "河南话/河南郑州金水区/河南郑州金水区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("henan_shangqiu", "河南话/河南商丘梁园区/河南商丘梁园区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("henan_lingbao", "河南话/河南三门峡灵宝/河南话三门峡灵宝例句学习");
        
        VARIANT_VIDEO_PATH_MAP.put("sichuan_chengdu", "四川话/四川话成都新都区/四川话成都新都区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("sichuan_leshan", "四川话/四川乐山市市中区/四川乐山市市中区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("sichuan_yibin", "四川话/四川宜宾翠屏/四川宜宾翠屏例句学习");
        VARIANT_VIDEO_PATH_MAP.put("sichuan_zigong", "四川话/四川自贡自流井/四川自贡自流井例句学习");
        VARIANT_VIDEO_PATH_MAP.put("sichuan_yaan", "四川话/四川话雅安雨城/四川话雅安雨城例句学习");
        
        DIALECT_VIDEO_PATH_MAP.put("henan", "河南话/河南商丘梁园区/河南商丘梁园区例句学习");
        DIALECT_VIDEO_PATH_MAP.put("sichuan", "四川话/四川话成都新都区/四川话成都新都区例句学习");
        DIALECT_VIDEO_PATH_MAP.put("wuyu", "吴语/吴语上海浦西中心城区/吴语上海浦西中心城区例句学习");
        DIALECT_VIDEO_PATH_MAP.put("yueyu", "粤语/粤语广东荔湾区/粤语广东荔湾区例句学习");
    }
    
    private String generateCosVideoUrl(String sentenceTitle, String dialect) {
        if (sentenceTitle == null || dialect == null) return null;
        
        String folderPath = DIALECT_VIDEO_PATH_MAP.get(dialect);
        if (folderPath == null) {
            folderPath = DIALECT_VIDEO_PATH_MAP.get("henan");
        }
        
        return COS_BASE_URL + folderPath + "/" + sentenceTitle + ".mp4";
    }

    @Override
    public List<Map<String, Object>> listQuiz(String type, Integer difficulty) {
        LambdaQueryWrapper<Quiz> q = new LambdaQueryWrapper<>();
        if (type != null && !type.isEmpty()) {
            q.eq(Quiz::getLevelType, type);
        }
        if (difficulty != null) {
            q.eq(Quiz::getDifficulty, difficulty);
        }
        q.orderByAsc(Quiz::getId);
        List<Quiz> list = quizMapper.selectList(q);
        return list.stream().map(this::toMapWithAnswer).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitAnswer(Long userId, Long quizId, String selectedOption, Integer durationMs) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        Quiz quiz = quizMapper.selectById(quizId);
        if (quiz == null) {
            throw new IllegalArgumentException("题目不存在");
        }

        String correct = normalizeOption(quiz.getCorrectOption());
        String selected = normalizeOption(selectedOption);
        boolean correctAnswer = correct != null && correct.equals(selected);
        
        int baseScore = correctAnswer ? 10 : 0;
        int speedBonus = 0;
        if (correctAnswer && durationMs != null && durationMs <= 5000) {
            speedBonus = 5;
        }
        int score = baseScore + speedBonus;

        saveQuizRecord(userId, quizId, selected, score, durationMs, "speed");

        if (correctAnswer) {
            userService.addCoin(userId, 1);
            dailyTaskService.progressTask(userId, "quiz_practice", 1);
        }

        return buildResult(correctAnswer, score, userId, speedBonus, correct);
    }

    @Override
    public List<Map<String, Object>> listRecord(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<QuizRecord> list = recordMapper.selectList(
                new LambdaQueryWrapper<QuizRecord>()
                        .eq(QuizRecord::getUserId, userId)
                        .orderByDesc(QuizRecord::getCreatedAt)
        );
        return list.stream().map(rec -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rec.getId());
            m.put("userId", rec.getUserId());
            m.put("quizId", rec.getQuizId());
            m.put("selectedOption", rec.getSelectedOption());
            m.put("score", rec.getScore());
            m.put("durationMs", rec.getDurationMs());
            m.put("createdAt", rec.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
    }

    private Map<String, Object> toMap(Quiz q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("levelType", q.getLevelType());
        m.put("questionText", q.getQuestionText());
        m.put("optionA", q.getOptionA());
        m.put("optionB", q.getOptionB());
        m.put("optionC", q.getOptionC());
        m.put("optionD", q.getOptionD());
        m.put("difficulty", q.getDifficulty());
        m.put("videoUrl", q.getVideoUrl());
        m.put("createdAt", q.getCreatedAt());
        return m;
    }

    private Map<String, Object> toMapWithAnswer(Quiz q) {
        Map<String, Object> m = toMap(q);
        m.put("correctOption", q.getCorrectOption());
        return m;
    }

    @Override
    public Map<String, Object> getStats(Long userId) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("weekRank", "NO.15");
        res.put("totalWins", 0);
        res.put("maxStreak", 0);
        if (userId == null) return res;
        List<QuizRecord> list = recordMapper.selectList(
                new LambdaQueryWrapper<QuizRecord>()
                        .eq(QuizRecord::getUserId, userId)
                        .orderByAsc(QuizRecord::getCreatedAt)
        );
        int totalWins = list.stream().mapToInt(r -> r.getScore() != null && r.getScore() > 0 ? 1 : 0).sum();
        int streak = 0, maxStreak = 0;
        for (QuizRecord r : list) {
            if (r.getScore() != null && r.getScore() > 0) {
                streak++;
                if (streak > maxStreak) maxStreak = streak;
            } else {
                streak = 0;
            }
        }
        res.put("totalWins", totalWins);
        res.put("maxStreak", maxStreak);
        return res;
    }

    @Override
    public Map<String, Integer> getBestScores(Long userId) {
        Map<String, Integer> res = new LinkedHashMap<>();
        if (userId == null) return res;
        
        // 查询该用户的所有答题记录，按时间排序
        List<QuizRecord> records = recordMapper.selectList(
                new LambdaQueryWrapper<QuizRecord>()
                        .eq(QuizRecord::getUserId, userId)
                        .orderByAsc(QuizRecord::getCreatedAt)
        );
        if (records.isEmpty()) return res;
        
        // 获取所有题目ID
        Set<Long> quizIds = records.stream().map(QuizRecord::getQuizId).collect(Collectors.toSet());
        
        // 获取Quiz表的题目类型
        List<Quiz> quizzes = quizMapper.selectBatchIds(quizIds);
        Map<Long, String> quizIdToType = quizzes.stream()
                .collect(Collectors.toMap(Quiz::getId, q -> q.getLevelType() != null ? q.getLevelType() : ""));
        
        // 获取DialectSentence表的题目（听音辨意）
        List<DialectSentence> sentences = sentenceMapper.selectBatchIds(quizIds);
        Map<Long, String> sentenceIdToType = new HashMap<>();
        for (DialectSentence s : sentences) {
            // 听音辨意统一标记为 "听音辨意" 类型
            sentenceIdToType.put(s.getId(), "听音辨意");
        }
        
        // 合并两种类型的映射
        Map<Long, String> idToType = new HashMap<>();
        idToType.putAll(quizIdToType);
        idToType.putAll(sentenceIdToType);
        
        // 按类型分组，计算每个类型的最佳成绩
        Map<String, Integer> typeBestScores = new HashMap<>();
        Map<String, Integer> typeCurrentSession = new HashMap<>();
        LocalDateTime lastRecordTime = null;
        
        for (QuizRecord r : records) {
            String type = idToType.get(r.getQuizId());
            if (type == null || type.isEmpty()) continue;
            
            int score = r.getScore() != null ? r.getScore() : 0;
            LocalDateTime recordTime = r.getCreatedAt();
            
            // 判断是否是新的游戏会话（超过5分钟视为新会话）
            boolean isNewSession = lastRecordTime == null || 
                    recordTime == null || 
                    java.time.Duration.between(lastRecordTime, recordTime).toMinutes() > 5;
            
            if (isNewSession) {
                // 保存上一个会话的分数
                if (typeCurrentSession.containsKey(type)) {
                    int sessionScore = typeCurrentSession.get(type);
                    typeBestScores.merge(type, sessionScore, Math::max);
                }
                // 开始新会话
                typeCurrentSession.put(type, score);
            } else {
                // 继续当前会话，累加分数
                typeCurrentSession.merge(type, score, Integer::sum);
            }
            
            lastRecordTime = recordTime;
        }
        
        // 保存最后一个会话的分数
        for (Map.Entry<String, Integer> entry : typeCurrentSession.entrySet()) {
            String type = entry.getKey();
            int sessionScore = entry.getValue();
            typeBestScores.merge(type, sessionScore, Math::max);
        }
        
        return typeBestScores;
    }

    private String normalizeOption(String s) {
        if (s == null || s.isEmpty()) return null;
        return s.trim().toUpperCase();
    }

    @Override
    public Map<String, Object> getRandomQuiz(String type) {
        LambdaQueryWrapper<Quiz> q = new LambdaQueryWrapper<>();
        if (type != null && !type.isEmpty()) {
            q.eq(Quiz::getLevelType, type);
        }
        List<Quiz> list = quizMapper.selectList(q);
        if (list.isEmpty()) {
            return new LinkedHashMap<>();
        }
        Random random = new Random();
        Quiz quiz = list.get(random.nextInt(list.size()));
        return toMap(quiz);
    }

    @Override
    public Map<String, Object> getListenMeaningQuiz(String dialect) {
        LambdaQueryWrapper<DialectSentence> q = new LambdaQueryWrapper<>();
        if (dialect != null && !dialect.isEmpty()) {
            q.eq(DialectSentence::getDialect, dialect);
        }
        List<DialectSentence> allSentences = sentenceMapper.selectList(q);
        if (allSentences.isEmpty()) {
            return new LinkedHashMap<>();
        }
        Random random = new Random();
        DialectSentence correctSentence = allSentences.get(random.nextInt(allSentences.size()));
        List<DialectSentence> otherSentences = allSentences.stream()
                .filter(s -> !s.getId().equals(correctSentence.getId()))
                .collect(Collectors.toList());
        Collections.shuffle(otherSentences);
        List<String> options = new ArrayList<>();
        options.add(correctSentence.getSentenceTitle());
        int optionCount = Math.min(3, otherSentences.size());
        for (int i = 0; i < optionCount; i++) {
            options.add(otherSentences.get(i).getSentenceTitle());
        }
        Collections.shuffle(options);
        String videoUrl = generateCosVideoUrl(correctSentence.getSentenceTitle(), correctSentence.getDialect());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", correctSentence.getId());
        result.put("videoUrl", videoUrl);
        result.put("sentenceTitle", correctSentence.getSentenceTitle());
        result.put("dialect", correctSentence.getDialect());
        result.put("optionA", options.size() > 0 ? options.get(0) : "");
        result.put("optionB", options.size() > 1 ? options.get(1) : "");
        result.put("optionC", options.size() > 2 ? options.get(2) : "");
        result.put("optionD", options.size() > 3 ? options.get(3) : "");
        return result;
    }

    private String getCorrectOptionLabel(List<String> options, String correctAnswer) {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).equals(correctAnswer)) {
                return String.valueOf((char) ('A' + i));
            }
        }
        return "A";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitListenMeaningAnswer(Long userId, Long sentenceId, String selectedText, Integer durationMs) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        DialectSentence sentence = sentenceMapper.selectById(sentenceId);
        if (sentence == null) {
            throw new IllegalArgumentException("例句不存在");
        }

        String correctTitle = sentence.getSentenceTitle();
        boolean correctAnswer = selectedText != null && selectedText.trim().equals(correctTitle != null ? correctTitle.trim() : "");
        
        int baseScore = correctAnswer ? 10 : 0;
        int speedBonus = 0;
        if (correctAnswer && durationMs != null && durationMs <= 5000) {
            speedBonus = 5;
        }
        int score = baseScore + speedBonus;

        saveQuizRecord(userId, sentenceId, selectedText, score, durationMs, "listen");

        if (correctAnswer) {
            userService.addCoin(userId, 1);
        }

        Map<String, Object> result = buildResult(correctAnswer, score, userId, speedBonus, correctTitle);
        return result;
    }

    private void saveQuizRecord(Long userId, Long quizId, String selectedOption, int score, Integer durationMs, String quizType) {
        QuizRecord r = new QuizRecord();
        r.setUserId(userId);
        r.setQuizId(quizId);
        r.setQuizType(quizType);
        r.setSelectedOption(selectedOption);
        r.setScore(score);
        r.setDurationMs(durationMs);
        recordMapper.insert(r);
    }

    private Map<String, Object> buildResult(boolean correctAnswer, int score, Long userId, int speedBonus, String correctAnswerText) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("correct", correctAnswer);
        res.put("score", score);
        res.put("speedBonus", speedBonus);
        res.put("coinEarned", correctAnswer ? 1 : 0);
        User user = userMapper.selectById(userId);
        res.put("currentCoin", user != null && user.getCoin() != null ? user.getCoin() : 0);
        res.put("correctAnswer", correctAnswerText != null ? correctAnswerText : "");
        return res;
    }
}
