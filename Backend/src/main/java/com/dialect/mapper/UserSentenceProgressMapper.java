package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.UserSentenceProgress;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface UserSentenceProgressMapper extends BaseMapper<UserSentenceProgress> {

    @Select("SELECT COUNT(*) FROM t_user_sentence_progress WHERE user_id = #{userId} AND dialect = #{dialect} AND learned = 1")
    int countLearnedByUserAndDialect(@Param("userId") Long userId, @Param("dialect") String dialect);

    @Select("SELECT COUNT(*) FROM t_user_sentence_progress WHERE user_id = #{userId} AND dialect = #{dialect} AND variant = #{variant} AND learned = 1")
    int countLearnedByUserAndDialectAndVariant(@Param("userId") Long userId, @Param("dialect") String dialect, @Param("variant") String variant);

    @Select("SELECT COUNT(DISTINCT variant) FROM t_user_sentence_progress WHERE user_id = #{userId} AND learned = 1 AND variant IS NOT NULL AND variant != ''")
    int countDistinctLearnedVariants(@Param("userId") Long userId);

    @Insert("INSERT INTO t_user_sentence_progress (user_id, sentence_id, dialect, variant, evaluation_score, learned, learned_at) " +
            "VALUES (#{userId}, #{sentenceId}, #{dialect}, #{variant}, #{score}, #{learned}, #{learnedAt}) " +
            "ON DUPLICATE KEY UPDATE " +
            "evaluation_score = IF(VALUES(evaluation_score) > evaluation_score, VALUES(evaluation_score), evaluation_score), " +
            "learned = IF(VALUES(learned) = 1, 1, learned), " +
            "learned_at = IF(VALUES(learned) = 1 AND learned = 0, VALUES(learned_at), learned_at)")
    int upsertProgress(@Param("userId") Long userId, @Param("sentenceId") Long sentenceId,
                       @Param("dialect") String dialect, @Param("variant") String variant,
                       @Param("score") int score, @Param("learned") int learned,
                       @Param("learnedAt") java.time.LocalDateTime learnedAt);
}