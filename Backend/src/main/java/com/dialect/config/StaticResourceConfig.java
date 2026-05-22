package com.dialect.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    @Value("${dialect.upload.video-path:D:/graduate/Backend/毕设方言素材/}")
    private String videoPath;
    
    @Value("${dialect.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/upload/video/**")
                .addResourceLocations("file:" + videoPath);
        
        registry.addResourceHandler("/upload/avatars/**")
                .addResourceLocations("file:" + uploadBaseDir + "/avatars/");
        
        registry.addResourceHandler("/upload/audio/**")
                .addResourceLocations("file:" + uploadBaseDir + "/audio/");
    }
}
