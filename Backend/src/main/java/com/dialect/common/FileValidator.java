package com.dialect.common;

import org.springframework.web.multipart.MultipartFile;

import java.util.Set;

public class FileValidator {

    private static final Set<String> AUDIO_EXTENSIONS = Set.of("mp3", "wav", "m4a", "aac", "ogg", "flac", "wma", "amr");
    private static final Set<String> AUDIO_CONTENT_TYPES = Set.of(
            "audio/mpeg", "audio/wav", "audio/x-wav", "audio/mp4", "audio/x-m4a",
            "audio/aac", "audio/ogg", "audio/flac", "audio/x-ms-wma", "audio/amr",
            "audio/wave", "audio/x-pn-wav"
    );
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp");
    private static final long MAX_AUDIO_SIZE = 10 * 1024 * 1024;
    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;

    public static String validateAudio(MultipartFile file) {
        if (file == null || file.isEmpty()) return "文件不能为空";
        if (file.getSize() > MAX_AUDIO_SIZE) return "音频文件不能超过10MB";
        String ext = getExtension(file.getOriginalFilename());
        if (ext == null || !AUDIO_EXTENSIONS.contains(ext.toLowerCase())) return "仅支持音频格式: mp3/wav/m4a/aac/ogg/flac/amr";
        String contentType = file.getContentType();
        if (contentType != null && !contentType.startsWith("audio/") && !AUDIO_CONTENT_TYPES.contains(contentType)) {
            return "文件类型不合法";
        }
        return null;
    }

    public static String validateImage(MultipartFile file) {
        if (file == null || file.isEmpty()) return "文件不能为空";
        if (file.getSize() > MAX_IMAGE_SIZE) return "图片文件不能超过5MB";
        String ext = getExtension(file.getOriginalFilename());
        if (ext == null || !IMAGE_EXTENSIONS.contains(ext.toLowerCase())) return "仅支持图片格式: jpg/png/gif/webp";
        String contentType = file.getContentType();
        if (contentType != null && !contentType.startsWith("image/")) return "文件类型不合法";
        return null;
    }

    private static String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) return null;
        return filename.substring(filename.lastIndexOf('.') + 1);
    }
}
