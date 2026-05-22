package com.dialect.service;

import com.dialect.entity.AudioTemplate;
import java.io.File;
import java.util.List;

public interface StandardAudioService {
    
    String getStandardAudioPath(String dialect, String sentenceTitle);
    
    boolean existsStandardAudio(String dialect, String sentenceTitle);
    
    File getStandardAudioFile(String dialect, String sentenceTitle);
    
    List<AudioTemplate> getMultiTemplates(Long sentenceId, String usageType);
    
    List<AudioTemplate> getMultiTemplatesByDialect(Long sentenceId, String dialect, String usageType);
    
    boolean hasMultiTemplates(Long sentenceId, String usageType);
}
