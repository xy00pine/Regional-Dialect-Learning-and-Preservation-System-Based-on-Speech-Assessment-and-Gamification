package com.dialect.util;

import java.io.*;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class AudioConverter {

    private static String ffmpegPath;
    private static boolean ffmpegAvailable = false;

    static {
        String os = System.getProperty("os.name", "").toLowerCase();
        String configPath = System.getProperty("ffmpeg.path");

        if (configPath != null && !configPath.isEmpty()) {
            ffmpegPath = configPath;
        } else if (os.contains("win")) {
            String[] possiblePaths = {
                "D:\\Tool\\ffmpeg-8.1-essentials_build\\bin\\ffmpeg.exe",
                "D:\\Tool\\ffmpeg\\bin\\ffmpeg.exe",
                "C:\\ffmpeg\\bin\\ffmpeg.exe",
                "C:\\Program Files\\ffmpeg\\bin\\ffmpeg.exe"
            };
            for (String path : possiblePaths) {
                if (new File(path).exists()) { ffmpegPath = path; break; }
            }
            if (ffmpegPath == null) {
                ffmpegPath = "ffmpeg";
                log.debug("FFmpeg not found in common paths, trying system PATH");
            }
        } else {
            ffmpegPath = "/usr/bin/ffmpeg";
        }

        File ffmpegFile = new File(ffmpegPath);
        if (ffmpegFile.exists() || "ffmpeg".equals(ffmpegPath)) {
            try {
                ProcessBuilder pb = new ProcessBuilder(ffmpegPath, "-version");
                pb.redirectErrorStream(true);
                Process p = pb.start();
                int exitCode = p.waitFor();
                ffmpegAvailable = (exitCode == 0);
                log.debug("FFmpeg available: {}, path: {}", ffmpegAvailable, ffmpegPath);
            } catch (Exception e) {
                log.debug("FFmpeg not available: {}", e.getMessage());
            }
        } else {
            log.debug("FFmpeg path not found: {}", ffmpegPath);
        }
    }

    public static boolean isFfmpegAvailable() { return ffmpegAvailable; }

    public static String convertToWav(String inputPath, String outputPath) throws IOException, InterruptedException {
        File inputFile = new File(inputPath);
        if (!inputFile.exists()) throw new IOException("Input file not found: " + inputPath);
        if (inputFile.length() == 0) throw new IOException("Input file is empty: " + inputPath);

        String format = detectAudioFormat(inputPath);
        log.debug("Audio format: {}, size: {} bytes", format, inputFile.length());

        if ("wav".equals(format)) {
            try {
                javax.sound.sampled.AudioInputStream ais = javax.sound.sampled.AudioSystem.getAudioInputStream(inputFile);
                javax.sound.sampled.AudioFormat af = ais.getFormat();
                ais.close();
                if (af.getSampleRate() == 16000 && af.getChannels() == 1 && af.getSampleSizeInBits() == 16) {
                    return inputPath;
                }
            } catch (Exception e) {
                log.debug("WAV format check failed: {}", e.getMessage());
            }
        }

        if (!ffmpegAvailable) {
            if ("wav".equals(format)) return inputPath;
            throw new IOException("FFmpeg not available, cannot convert audio format");
        }

        File outputFile = new File(outputPath);
        File parentDir = outputFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) parentDir.mkdirs();

        ProcessBuilder pb = new ProcessBuilder(
            ffmpegPath, "-y", "-i", inputPath,
            "-ar", "16000", "-ac", "1", "-acodec", "pcm_s16le", "-f", "wav", outputPath
        );
        pb.redirectErrorStream(true);
        Process process = pb.start();

        StringBuilder output = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) { output.append(line).append("\n"); }

        boolean finished = process.waitFor(30, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            throw new IOException("FFmpeg conversion timed out (30s)");
        }
        int exitCode = process.exitValue();
        if (exitCode != 0) {
            log.error("FFmpeg conversion failed, exit code: {}", exitCode);
            throw new IOException("FFmpeg conversion failed, exit code: " + exitCode);
        }

        if (!outputFile.exists() || outputFile.length() == 0) {
            throw new IOException("Converted file not found or empty: " + outputPath);
        }

        log.debug("Conversion success: {}, size: {} bytes", outputPath, outputFile.length());
        return outputPath;
    }

    public static String detectAudioFormat(String filePath) throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath)) {
            byte[] header = new byte[12];
            int bytesRead = fis.read(header);

            if (bytesRead >= 4) {
                if (header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F') return "wav";
                if (header[0] == 0x1A && header[1] == 0x45 && header[2] == 0xDF && header[3] == 0xA3) return "webm";
                if (header[0] == 0xFF && (header[1] & 0xE0) == 0xE0) return "mp3";
                if (header[0] == 0xFF && (header[1] & 0xF0) == 0xF0) return "aac";
                if (bytesRead >= 8 && header[4] == 'f' && header[5] == 't' && header[6] == 'y' && header[7] == 'p') return "mp4";
                if (header[0] == 'O' && header[1] == 'g' && header[2] == 'g' && header[3] == 'S') return "ogg";
                if (header[0] == 'f' && header[1] == 'L' && header[2] == 'a' && header[3] == 'C') return "flac";
            }

            String fileName = filePath.toLowerCase();
            if (fileName.endsWith(".mp3")) return "mp3";
            if (fileName.endsWith(".aac")) return "aac";
            if (fileName.endsWith(".m4a")) return "mp4";
            if (fileName.endsWith(".webm")) return "webm";
            if (fileName.endsWith(".ogg")) return "ogg";
            if (fileName.endsWith(".flac")) return "flac";
            if (fileName.endsWith(".wav")) return "wav";

            return "unknown";
        }
    }
}
