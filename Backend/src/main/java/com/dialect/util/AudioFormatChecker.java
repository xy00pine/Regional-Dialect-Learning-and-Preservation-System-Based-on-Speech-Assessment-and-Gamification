package com.dialect.util;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.File;

public class AudioFormatChecker {
    public static void main(String[] args) {
        if (args.length < 1) {
            System.out.println("用法: java AudioFormatChecker <音频文件路径>");
            return;
        }
        
        String audioPath = args[0];
        File audioFile = new File(audioPath);
        
        if (!audioFile.exists()) {
            System.out.println("文件不存在: " + audioPath);
            return;
        }
        
        System.out.println("文件路径: " + audioPath);
        System.out.println("文件大小: " + audioFile.length() + " 字节");
        
        try {
            AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(audioFile);
            AudioFormat format = audioInputStream.getFormat();
            
            System.out.println("\n音频格式信息:");
            System.out.println("  编码: " + format.getEncoding());
            System.out.println("  采样率: " + format.getSampleRate() + " Hz");
            System.out.println("  位深度: " + format.getSampleSizeInBits() + " bits");
            System.out.println("  声道数: " + format.getChannels());
            System.out.println("  帧大小: " + format.getFrameSize() + " bytes");
            System.out.println("  帧率: " + format.getFrameRate());
            System.out.println("  大端序: " + format.isBigEndian());
            System.out.println("  完整格式: " + format);
            
            long frameLength = audioInputStream.getFrameLength();
            double duration = frameLength / format.getFrameRate();
            System.out.println("  音频时长: " + duration + " 秒");
            System.out.println("  帧数: " + frameLength);
            
            AudioFormat targetFormat = new AudioFormat(
                16000,
                16,
                1,
                true,
                false
            );
            
            System.out.println("\n目标格式: " + targetFormat);
            System.out.println("是否支持转换: " + AudioSystem.isConversionSupported(targetFormat, format));
            
            audioInputStream.close();
        } catch (Exception e) {
            System.out.println("\n错误: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
        }
    }
}
