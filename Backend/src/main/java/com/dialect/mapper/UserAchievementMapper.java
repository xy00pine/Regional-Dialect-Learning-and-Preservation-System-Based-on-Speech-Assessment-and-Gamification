package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.UserAchievement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserAchievementMapper extends BaseMapper<UserAchievement> {
    
    @Select("SELECT * FROM t_user_achievement WHERE user_id = #{userId} AND achievement_id = #{achievementId}")
    UserAchievement findByUserAndAchievement(@Param("userId") Long userId, @Param("achievementId") Long achievementId);
    
    @Update("UPDATE t_user_achievement SET progress = progress + 1 WHERE user_id = #{userId} AND achievement_id = #{achievementId}")
    int incrementProgress(@Param("userId") Long userId, @Param("achievementId") Long achievementId);
}
