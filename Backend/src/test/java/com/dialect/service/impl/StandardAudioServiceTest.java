package com.dialect.service.impl;

import org.junit.jupiter.api.Test;
import java.io.File;

public class StandardAudioServiceTest {

    @Test
    public void testFindStandardAudioFile() {
        String localAudioPath = "d:/graduate/standard_audio";
        String dialect = "henan";
        
        String[] testTitles = {
            "你告诉他这件事了吗？",
            "你在唱什么？",
            "你平时抽烟吗？",
            "叫小强一起去电影院看《刘三姐》",
            "我上个月借了他三百块钱",
            "我吃过兔子肉，你吃过没有？",
            "明天王经理会来公司吗？",
            "王先生的刀开得很好",
            "上次只买了一本书",
            "他一高兴就唱起歌来了"
        };
        
        for (String title : testTitles) {
            File result = findStandardAudioFile(localAudioPath, dialect, title);
            if (result != null) {
                System.out.println("✓ 匹配成功: " + title + " -> " + result.getName());
            } else {
                System.out.println("✗ 匹配失败: " + title);
            }
        }
    }
    
    private File findStandardAudioFile(String localAudioPath, String dialect, String sentenceTitle) {
        File dialectDir = new File(localAudioPath, dialect);
        if (!dialectDir.exists() || !dialectDir.isDirectory()) {
            System.out.println("方言目录不存在: " + dialectDir.getAbsolutePath());
            return null;
        }
        
        File exactFile = new File(dialectDir, sentenceTitle + ".wav");
        if (exactFile.exists()) {
            return exactFile;
        }
        
        File[] audioFiles = dialectDir.listFiles((dir, name) -> 
            name.endsWith(".wav") && name.contains(sentenceTitle)
        );
        
        if (audioFiles != null && audioFiles.length > 0) {
            return audioFiles[0];
        }
        
        String cleanTitle = sentenceTitle.replaceAll("[？?！!。，,、]", "");
        audioFiles = dialectDir.listFiles((dir, name) -> {
            if (!name.endsWith(".wav")) return false;
            String cleanName = name.replaceAll("[？?！!。，,、]", "");
            return cleanName.contains(cleanTitle);
        });
        
        if (audioFiles != null && audioFiles.length > 0) {
            return audioFiles[0];
        }
        
        audioFiles = dialectDir.listFiles((dir, name) -> {
            if (!name.endsWith(".wav")) return false;
            String[] parts = name.split("[abAB]\\.");
            for (String part : parts) {
                if (part.contains(sentenceTitle)) {
                    return true;
                }
            }
            return false;
        });
        
        if (audioFiles != null && audioFiles.length > 0) {
            return audioFiles[0];
        }
        
        return null;
    }
}
