package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.QuizRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface QuizRecordMapper extends BaseMapper<QuizRecord> {

    @Select("SELECT user_id, SUM(score) as total_score, COUNT(*) as attempt_count " +
            "FROM t_quiz_record " +
            "GROUP BY user_id " +
            "ORDER BY total_score DESC " +
            "LIMIT #{limit}")
    List<Map<String, Object>> findTotalScoreRanking(@Param("limit") int limit);

    @Select("SELECT user_id, SUM(score) as total_score, COUNT(*) as attempt_count " +
            "FROM t_quiz_record " +
            "WHERE created_at BETWEEN #{startTime} AND #{endTime} " +
            "GROUP BY user_id " +
            "ORDER BY total_score DESC " +
            "LIMIT #{limit}")
    List<Map<String, Object>> findWeeklyScoreRanking(@Param("startTime") java.time.LocalDateTime startTime,
                                                       @Param("endTime") java.time.LocalDateTime endTime,
                                                       @Param("limit") int limit);
}
