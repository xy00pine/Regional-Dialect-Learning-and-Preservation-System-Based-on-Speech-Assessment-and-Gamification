package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.DialectVideo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DialectVideoMapper extends BaseMapper<DialectVideo> {

    @Select("SELECT video_url FROM t_dialect_video WHERE sentence_id = #{sentenceId} AND dialect = #{dialect} AND variant = #{variant} LIMIT 1")
    String findVideoUrl(@Param("sentenceId") Long sentenceId, @Param("dialect") String dialect, @Param("variant") String variant);

    @Select("SELECT video_url FROM t_dialect_video WHERE sentence_id = #{sentenceId} AND dialect = #{dialect} AND variant IS NULL LIMIT 1")
    String findVideoUrlByDialect(@Param("sentenceId") Long sentenceId, @Param("dialect") String dialect);
}
