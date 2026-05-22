package com.dialect.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "dialect.cos")
public class CosConfig {

    private String region = "ap-beijing";
    private String standardBucket = "standard-audio-1300044020";
    private String testBucket = "test-audio-1300044020";
    private String materialBucket = "sucai-1300044020";
    private String localCacheDir = "./cos_cache";
}
