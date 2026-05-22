package com.dialect.service;

import java.io.File;
import java.util.List;
import java.util.Map;

public interface CosAudioService {

    File downloadStandardAudio(String dialect, String sentenceTitle);

    File downloadTestAudio(String cosKey);

    File downloadFromBucket(String bucket, String cosKey);

    boolean existsInBucket(String bucket, String cosKey);

    String getStandardAudioUrl(String dialect, String sentenceTitle);

    String getTestAudioUrl(String cosKey);

    List<String> listAllKeys(String bucket);

    Map<String, Long> countByPrefix(String bucket, int prefixSegments);
}
