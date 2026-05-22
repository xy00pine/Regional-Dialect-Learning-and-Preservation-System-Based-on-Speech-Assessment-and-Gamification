package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.PronunciationAttempt;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface PronunciationAttemptMapper extends BaseMapper<PronunciationAttempt> {
    
    @Select("SELECT DATE(create_time) as date, AVG(score) as avg_score, " +
            "AVG(mfcc_score) as avg_mfcc_score, AVG(f0_score) as avg_f0_score, " +
            "COUNT(*) as attempt_count " +
            "FROM t_pronunciation_attempt " +
            "WHERE user_id = #{userId} " +
            "GROUP BY DATE(create_time) " +
            "ORDER BY DATE(create_time) DESC " +
            "LIMIT #{limit}")
    List<Map<String, Object>> findDailyScoreHistory(@Param("userId") Long userId, @Param("limit") int limit);
    
    @Select("SELECT * FROM t_pronunciation_attempt " +
            "WHERE user_id = #{userId} AND sentence_id = #{sentenceId} " +
            "ORDER BY create_time DESC " +
            "LIMIT #{limit}")
    List<PronunciationAttempt> findByUserAndSentence(@Param("userId") Long userId, 
                                                       @Param("sentenceId") Long sentenceId, 
                                                       @Param("limit") int limit);
    
    @Select("SELECT MAX(score) as best_score, COUNT(*) as attempt_count " +
            "FROM t_pronunciation_attempt " +
            "WHERE user_id = #{userId} AND sentence_id = #{sentenceId}")
    Map<String, Object> findBestScoreAndCount(@Param("userId") Long userId, @Param("sentenceId") Long sentenceId);
    
    @Select("SELECT score, create_time FROM t_pronunciation_attempt " +
            "WHERE user_id = #{userId} " +
            "ORDER BY create_time ASC " +
            "LIMIT 100")
    List<Map<String, Object>> findAllScoresForTrend(@Param("userId") Long userId);
    
    @Select("SELECT * FROM t_pronunciation_attempt WHERE create_time BETWEEN #{startTime} AND #{endTime}")
    List<PronunciationAttempt> findByCreateTimeBetween(@Param("startTime") java.time.LocalDateTime startTime, 
                                                        @Param("endTime") java.time.LocalDateTime endTime);
    
    @Select("SELECT * FROM t_pronunciation_attempt WHERE user_id = #{userId}")
    List<PronunciationAttempt> findByUserId(@Param("userId") Long userId);

    @Select("SELECT user_id, SUM(score) as total_score, COUNT(*) as attempt_count " +
            "FROM t_pronunciation_attempt " +
            "GROUP BY user_id " +
            "ORDER BY total_score DESC " +
            "LIMIT #{limit}")
    List<Map<String, Object>> findTotalScoreRanking(@Param("limit") int limit);

    @Select("SELECT user_id, SUM(score) as total_score, COUNT(*) as attempt_count " +
            "FROM t_pronunciation_attempt " +
            "WHERE create_time BETWEEN #{startTime} AND #{endTime} " +
            "GROUP BY user_id " +
            "ORDER BY total_score DESC " +
            "LIMIT #{limit}")
    List<Map<String, Object>> findWeeklyScoreRanking(@Param("startTime") java.time.LocalDateTime startTime,
                                                       @Param("endTime") java.time.LocalDateTime endTime,
                                                       @Param("limit") int limit);
}
