package com.dialect.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ResourceConfig implements WebMvcConfigurer {

    @Value("${dialect.resource.material-path:d:/graduate/毕设方言素材}")
    private String materialPath;

    @Value("${dialect.resource.standard-audio-path:d:/graduate/standard_audio}")
    private String standardAudioPath;

    @Value("${dialect.upload.base-dir:./uploads}")
    private String uploadPath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/material/**")
                .addResourceLocations("file:" + materialPath + "/");

        registry.addResourceHandler("/standard_audio/**")
                .addResourceLocations("file:" + standardAudioPath + "/");

        registry.addResourceHandler("/upload/**")
                .addResourceLocations("file:" + uploadPath + "/");
    }
}
