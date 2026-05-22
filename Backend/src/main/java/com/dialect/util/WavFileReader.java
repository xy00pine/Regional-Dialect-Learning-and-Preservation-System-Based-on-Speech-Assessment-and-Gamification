package com.dialect.util;

import java.io.*;

public class WavFileReader {
    
    public static short[] readWavFile(String filePath) throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath);
             BufferedInputStream bis = new BufferedInputStream(fis);
             DataInputStream dis = new DataInputStream(bis)) {
            
            // RIFF header
            byte[] riff = new byte[4];
            dis.readFully(riff);
            if (!new String(riff).equals("RIFF")) {
                throw new IOException("不是有效的WAV文件: 缺少RIFF头");
            }
            
            // File size
            dis.readInt();
            
            // WAVE header
            byte[] wave = new byte[4];
            dis.readFully(wave);
            if (!new String(wave).equals("WAVE")) {
                throw new IOException("不是有效的WAV文件: 缺少WAVE头");
            }
            
            // Find data chunk
            int audioFormat = 1;
            int numChannels = 1;
            int sampleRate = 16000;
            int bitsPerSample = 16;
            int dataSize = 0;
            
            boolean foundData = false;
            while (!foundData) {
                byte[] chunkId = new byte[4];
                dis.readFully(chunkId);
                int chunkSize = Integer.reverseBytes(dis.readInt());
                
                String chunkName = new String(chunkId);
                
                if (chunkName.equals("fmt ")) {
                    audioFormat = Short.reverseBytes(dis.readShort()) & 0xFFFF;
                    numChannels = Short.reverseBytes(dis.readShort()) & 0xFFFF;
                    sampleRate = Integer.reverseBytes(dis.readInt());
                    dis.readInt(); // byte rate
                    dis.readShort(); // block align
                    bitsPerSample = Short.reverseBytes(dis.readShort()) & 0xFFFF;
                    
                    // Skip extra format bytes if any
                    if (chunkSize > 16) {
                        dis.skipBytes(chunkSize - 16);
                    }
                } else if (chunkName.equals("data")) {
                    dataSize = chunkSize;
                    foundData = true;
                } else {
                    // Skip unknown chunk
                    dis.skipBytes(chunkSize);
                }
            }
            
            System.out.println("WAV文件信息:");
            System.out.println("  音频格式: " + (audioFormat == 1 ? "PCM" : "其他(" + audioFormat + ")"));
            System.out.println("  声道数: " + numChannels);
            System.out.println("  采样率: " + sampleRate);
            System.out.println("  位深度: " + bitsPerSample);
            System.out.println("  数据大小: " + dataSize + " 字节");
            
            if (audioFormat != 1) {
                throw new IOException("不支持的音频格式: " + audioFormat + " (仅支持PCM)");
            }
            
            if (bitsPerSample != 16) {
                throw new IOException("不支持的位深度: " + bitsPerSample + " (仅支持16位)");
            }
            
            // Read audio data
            int numSamples = dataSize / (numChannels * 2);
            short[] samples = new short[numSamples];
            
            byte[] buffer = new byte[dataSize];
            dis.readFully(buffer);
            
            for (int i = 0; i < numSamples; i++) {
                int byteIndex = i * numChannels * 2;
                // Little-endian
                samples[i] = (short) ((buffer[byteIndex + 1] << 8) | (buffer[byteIndex] & 0xFF));
            }
            
            return samples;
        }
    }
    
    public static void main(String[] args) {
        if (args.length < 1) {
            System.out.println("用法: java WavFileReader <WAV文件路径>");
            return;
        }
        
        try {
            short[] samples = readWavFile(args[0]);
            System.out.println("成功读取 " + samples.length + " 个采样点");
            System.out.println("音频时长: " + (samples.length / 16000.0) + " 秒");
        } catch (IOException e) {
            System.out.println("错误: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
