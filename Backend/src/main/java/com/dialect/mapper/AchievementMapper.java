package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.Achievement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AchievementMapper extends BaseMapper<Achievement> {
    
    @Select("SELECT * FROM t_achievement WHERE condition_type = #{conditionType}")
    List<Achievement> findByConditionType(@Param("conditionType") String conditionType);
    
    @Select("SELECT * FROM t_achievement WHERE code = #{code}")
    Achievement findByCode(@Param("code") String code);
}
