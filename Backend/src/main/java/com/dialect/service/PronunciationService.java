package com.dialect.service;

import com.dialect.dto.PronunciationResultVO;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/** 发音练习业务接口 */
public interface PronunciationService {

    /** 提交一次发音练习，返回评分、反馈、方言币、是否通过 */
    PronunciationResultVO submit(Long userId, Long levelId, MultipartFile audio) throws IOException;
    
    /** 提交例句发音评测，使用DTW算法与标准音频对比 */
    PronunciationResultVO submitSentenceEvaluation(Long userId, Long sentenceId, String dialect, String variant, MultipartFile audio) throws IOException;

    /** 获取异步增强评测结果（讯飞+豆包），null表示尚未完成 */
    PronunciationResultVO getEnhancedResult(String evalId);
}
