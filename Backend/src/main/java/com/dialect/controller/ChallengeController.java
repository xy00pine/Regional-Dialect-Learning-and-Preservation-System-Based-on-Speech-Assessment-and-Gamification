package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.entity.UserUnlockedVariant;
import com.dialect.mapper.UserUnlockedVariantMapper;
import com.dialect.service.ChallengeService;
import com.dialect.vo.ChallengeResultVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.File;
import java.io.IOException;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/challenge")
public class ChallengeController {
    
    @Autowired
    private ChallengeService challengeService;
    
    @Autowired
    private UserUnlockedVariantMapper userUnlockedVariantMapper;
    
    @PostMapping("/evaluate")
    public Result<ChallengeResultVO> evaluateChallenge(
            @RequestParam Long userId,
            @RequestParam Long sentenceId,
            @RequestParam String dialect,
            @RequestParam("audio") MultipartFile audioFile) {
        
        File tempFile = null;
        try {
            String originalFilename = audioFile.getOriginalFilename();
            String extension = ".mp3";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            
            tempFile = File.createTempFile("challenge_", "_" + System.currentTimeMillis() + extension);
            audioFile.transferTo(tempFile);
            
            log.info("接收音频文件: {}, 大小: {} bytes", tempFile.getAbsolutePath(), tempFile.length());
            
            if (tempFile.length() == 0) {
                return Result.fail("上传的音频文件为空");
            }
            
            ChallengeResultVO result = challengeService.evaluateChallenge(userId, sentenceId, dialect, tempFile);
            
            return Result.ok(result);
            
        } catch (IOException e) {
            log.error("Error processing challenge audio", e);
            return Result.fail("音频处理失败: " + e.getMessage());
        } catch (InterruptedException e) {
            log.error("Audio conversion interrupted", e);
            Thread.currentThread().interrupt();
            return Result.fail("音频转换被中断");
        } catch (UnsupportedAudioFileException e) {
            log.error("Unsupported audio format", e);
            return Result.fail("不支持的音频格式: " + e.getMessage());
        } catch (Exception e) {
            log.error("Unexpected error during challenge evaluation", e);
            return Result.fail("评测失败: " + e.getMessage());
        } finally {
            if (tempFile != null && tempFile.exists()) {
                tempFile.delete();
            }
        }
    }
    
    @GetMapping("/unlocked")
    public Result<List<UserUnlockedVariant>> getUnlockedVariants(@RequestParam Long userId) {
        List<UserUnlockedVariant> variants = userUnlockedVariantMapper.findByUserId(userId);
        return Result.ok(variants);
    }
}
