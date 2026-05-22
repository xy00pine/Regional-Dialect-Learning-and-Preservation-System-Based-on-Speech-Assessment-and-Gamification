package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    
    @Select("SELECT * FROM t_user WHERE open_id = #{openId}")
    User selectByOpenId(String openId);

    @Update("UPDATE t_user SET coin = coin + #{delta} WHERE id = #{userId}")
    int addCoin(Long userId, int delta);
}