package com.dialect.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dialect.entity.AudioTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AudioTemplateMapper extends BaseMapper<AudioTemplate> {
    
    @Select("SELECT * FROM t_audio_template " +
            "WHERE sentence_id = #{sentenceId} " +
            "AND (usage_type = #{usageType} OR usage_type = 'both') " +
            "AND is_active = 1 " +
            "ORDER BY is_primary DESC, priority DESC, id ASC")
    List<AudioTemplate> findBySentenceAndUsage(@Param("sentenceId") Long sentenceId, 
                                               @Param("usageType") String usageType);
    
    @Select("SELECT * FROM t_audio_template " +
            "WHERE sentence_id = #{sentenceId} " +
            "AND dialect = #{dialect} " +
            "AND (usage_type = #{usageType} OR usage_type = 'both') " +
            "AND is_active = 1 " +
            "ORDER BY is_primary DESC, priority DESC, id ASC")
    List<AudioTemplate> findBySentenceAndDialectAndUsage(@Param("sentenceId") Long sentenceId,
                                                         @Param("dialect") String dialect,
                                                         @Param("usageType") String usageType);
    
    @Select("SELECT * FROM t_audio_template " +
            "WHERE dialect = #{dialect} " +
            "AND variant = #{variant} " +
            "AND (usage_type = #{usageType} OR usage_type = 'both') " +
            "AND is_active = 1 " +
            "ORDER BY is_primary DESC, priority DESC, id ASC")
    List<AudioTemplate> findByVariantAndUsage(@Param("dialect") String dialect,
                                              @Param("variant") String variant,
                                              @Param("usageType") String usageType);
    
    @Select("SELECT DISTINCT speaker_id, speaker_name, speaker_region " +
            "FROM t_audio_template " +
            "WHERE dialect = #{dialect} AND is_active = 1")
    List<AudioTemplate> findSpeakersByDialect(@Param("dialect") String dialect);
    
    @Select("SELECT COUNT(*) FROM t_audio_template " +
            "WHERE sentence_id = #{sentenceId} " +
            "AND (usage_type = #{usageType} OR usage_type = 'both') " +
            "AND is_active = 1")
    int countBySentenceAndUsage(@Param("sentenceId") Long sentenceId, 
                                @Param("usageType") String usageType);
    
    @Select("SELECT * FROM t_audio_template " +
            "WHERE sentence_id = #{sentenceId} " +
            "AND dialect = #{dialect} " +
            "AND variant = #{variant} " +
            "AND (usage_type = #{usageType} OR usage_type = 'both') " +
            "AND is_active = 1 " +
            "ORDER BY is_primary DESC, priority DESC, id ASC")
    List<AudioTemplate> findBySentenceAndVariantAndUsage(@Param("sentenceId") Long sentenceId,
                                                         @Param("dialect") String dialect,
                                                         @Param("variant") String variant,
                                                         @Param("usageType") String usageType);

    // == 原 VariantTemplateMapper 方法迁移 ==

    @Select("SELECT * FROM t_audio_template WHERE sentence_id = #{sentenceId} AND dialect = #{dialect} AND is_active = 1")
    List<AudioTemplate> findBySentenceAndDialect(@Param("sentenceId") Long sentenceId, @Param("dialect") String dialect);
    
    @Select("SELECT * FROM t_audio_template WHERE sentence_id = #{sentenceId} AND variant = #{variant} AND is_active = 1")
    List<AudioTemplate> findBySentenceAndVariant(@Param("sentenceId") Long sentenceId, @Param("variant") String variant);
    
    @Select("SELECT * FROM t_audio_template WHERE sentence_id = #{sentenceId} AND is_primary = 1 AND is_active = 1")
    List<AudioTemplate> findPrimaryTemplates(@Param("sentenceId") Long sentenceId);
    
    @Select("SELECT * FROM t_audio_template WHERE sentence_id = #{sentenceId} AND is_active = 1")
    List<AudioTemplate> findAllTemplates(@Param("sentenceId") Long sentenceId);
    
    @Select("SELECT * FROM t_audio_template WHERE sentence_id = #{sentenceId} AND dialect = #{dialect} AND is_active = 1")
    List<AudioTemplate> findAllTemplatesByDialect(@Param("sentenceId") Long sentenceId, @Param("dialect") String dialect);
    
    @Select("SELECT DISTINCT variant, variant_name FROM t_audio_template WHERE dialect = #{dialect} AND is_active = 1 AND variant_name IS NOT NULL")
    List<AudioTemplate> findDistinctVariants(@Param("dialect") String dialect);
    
    @Select("SELECT * FROM t_audio_template WHERE dialect = #{dialect} AND variant = #{variant} AND is_primary = 1 AND is_active = 1")
    List<AudioTemplate> findPrimaryByVariant(@Param("dialect") String dialect, @Param("variant") String variant);
    
    @Select("<script>" +
            "SELECT * FROM t_audio_template WHERE variant = #{variant} AND is_active = 1 " +
            "<if test='sentenceId != null'> AND sentence_id = #{sentenceId}</if>" +
            "</script>")
    List<AudioTemplate> findByVariant(@Param("sentenceId") Long sentenceId, @Param("variant") String variant);

    @Select("SELECT * FROM t_audio_template WHERE sentence_id = #{sentenceId} AND variant = #{variant} AND is_primary = 1 AND is_active = 1")
    List<AudioTemplate> findPrimaryBySentenceAndVariant(@Param("sentenceId") Long sentenceId, @Param("variant") String variant);
}
