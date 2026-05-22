package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.DialectRegion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface DialectRegionMapper extends BaseMapper<DialectRegion> {
    
    @Select("SELECT * FROM t_dialect_region WHERE dialect = #{dialect} ORDER BY sort_order")
    List<DialectRegion> findByDialect(String dialect);
    
    @Select("SELECT * FROM t_dialect_region WHERE variant = #{variant}")
    DialectRegion findByVariant(String variant);
}
