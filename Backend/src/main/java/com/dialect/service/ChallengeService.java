package com.dialect.service;

import com.dialect.vo.ChallengeResultVO;

import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.File;
import java.io.IOException;

public interface ChallengeService {
    
    ChallengeResultVO evaluateChallenge(Long userId, Long sentenceId, String dialect, File userAudio) throws IOException, InterruptedException, UnsupportedAudioFileException;
    
    ChallengeResultVO evaluateWithAllVariants(Long userId, Long sentenceId, String dialect, File userAudio) throws IOException, InterruptedException, UnsupportedAudioFileException;
}
