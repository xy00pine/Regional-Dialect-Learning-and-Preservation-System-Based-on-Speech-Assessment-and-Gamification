package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.UserUnlockedVariant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserUnlockedVariantMapper extends BaseMapper<UserUnlockedVariant> {
    
    @Select("SELECT * FROM t_user_unlocked_variant WHERE user_id = #{userId}")
    List<UserUnlockedVariant> findByUserId(@Param("userId") Long userId);
    
    @Select("SELECT * FROM t_user_unlocked_variant WHERE user_id = #{userId} AND variant = #{variant}")
    UserUnlockedVariant findByUserAndVariant(@Param("userId") Long userId, @Param("variant") String variant);
    
    @Select("SELECT COUNT(DISTINCT variant) FROM t_user_unlocked_variant WHERE user_id = #{userId}")
    int countDistinctVariants(@Param("userId") Long userId);
    
    @Update("UPDATE t_user_unlocked_variant SET best_score = GREATEST(best_score, #{score}), unlock_count = unlock_count + 1, last_unlock_at = NOW() WHERE user_id = #{userId} AND variant = #{variant}")
    int updateScore(@Param("userId") Long userId, @Param("variant") String variant, @Param("score") Integer score);
}
