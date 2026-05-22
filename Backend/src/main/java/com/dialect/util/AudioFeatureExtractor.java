package com.dialect.util;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class AudioFeatureExtractor {

    private static final int SAMPLE_RATE = 16000;
    private static final int FRAME_SIZE = 400;
    private static final int HOP_SIZE = 160;
    private static final int NUM_MFCC = 21;
    private static final int NUM_MEL_FILTERS = 26;
    private static final double PRE_EMPHASIS = 0.97;

    private static final double SILENCE_RMS_THRESHOLD = 0.005;

    public static double[][] extractMFCC(String audioPath) throws UnsupportedAudioFileException, IOException {
        File audioFile = new File(audioPath);
        if (!audioFile.exists()) {
            throw new IOException("音频文件不存在: " + audioPath);
        }

        String actualPath = audioPath;
        String format = detectAudioFormat(audioPath);
        log.debug("检测到音频格式: {}", format);

        if (!"wav".equals(format)) {
            String convertedPath = audioPath.replaceAll("\\.[^.]+$", "_converted.wav");
            try {
                actualPath = AudioConverter.convertToWav(audioPath, convertedPath);
                log.debug("音频已转换为WAV格式: {}", actualPath);
            } catch (Exception e) {
                throw new IOException("音频格式转换失败: " + e.getMessage(), e);
            }
        }

        AudioInputStream audioInputStream = null;
        AudioInputStream convertedStream = null;

        try {
            audioInputStream = AudioSystem.getAudioInputStream(new File(actualPath));
            AudioFormat formatObj = audioInputStream.getFormat();
            log.debug("原始音频格式: {}", formatObj);

            AudioFormat targetFormat = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
            if (!AudioSystem.isConversionSupported(targetFormat, formatObj)) {
                throw new UnsupportedAudioFileException("不支持的音频格式转换: " + formatObj + " -> " + targetFormat);
            }

            convertedStream = AudioSystem.getAudioInputStream(targetFormat, audioInputStream);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = convertedStream.read(buffer)) != -1) {
                baos.write(buffer, 0, bytesRead);
            }

            byte[] audioData = baos.toByteArray();
            if (audioData.length < FRAME_SIZE * 2) {
                throw new IOException("音频数据太短，无法进行特征提取: " + audioData.length + " 字节");
            }

            double[] samples = new double[audioData.length / 2];
            for (int i = 0; i < samples.length; i++) {
                samples[i] = ((audioData[i * 2 + 1] << 8) | (audioData[i * 2] & 0xFF)) / 32768.0;
            }

            double rawRms = computeRMS(samples);
            if (rawRms < SILENCE_RMS_THRESHOLD) {
                log.warn("extractMFCC: 原始RMS={} < {}，判定为静音，返回空特征", String.format("%.6f", rawRms), SILENCE_RMS_THRESHOLD);
                return new double[0][];
            }

            samples = normalizeVolume(samples);
            samples = preEmphasis(samples);

            List<double[]> allFrames = new ArrayList<>();
            List<Double> allEnergies = new ArrayList<>();
            for (int i = 0; i + FRAME_SIZE <= samples.length; i += HOP_SIZE) {
                double[] frame = new double[FRAME_SIZE];
                double energy = 0;
                for (int j = 0; j < FRAME_SIZE; j++) {
                    frame[j] = samples[i + j] * hammingWindow(j, FRAME_SIZE);
                    energy += samples[i + j] * samples[i + j];
                }
                allFrames.add(frame);
                allEnergies.add(Math.sqrt(energy / FRAME_SIZE));
            }

            List<Integer> voiceFrameIndices = detectVoiceFrames(allEnergies);
            if (voiceFrameIndices.isEmpty()) {
                log.debug("VAD检测: 未检测到语音帧，返回空特征");
                return new double[0][];
            }

            log.debug("VAD检测: 总帧数={}, 语音帧数={}", allFrames.size(), voiceFrameIndices.size());

            List<double[]> featureList = new ArrayList<>();
            for (int idx : voiceFrameIndices) {
                double[] frame = allFrames.get(idx);
                double[] features = extractMFCCFeatures(frame);
                featureList.add(features);
            }

            if (featureList.isEmpty()) {
                throw new IOException("无法提取音频特征，音频可能太短");
            }

            double[][] features = featureList.toArray(new double[0][]);
            features = applyCMVN(features);
            return features;
        } finally {
            if (convertedStream != null) { try { convertedStream.close(); } catch (IOException e) {} }
            if (audioInputStream != null) { try { audioInputStream.close(); } catch (IOException e) {} }
        }
    }

    private static double computeRMS(double[] samples) {
        double sumSquares = 0;
        for (double s : samples) {
            sumSquares += s * s;
        }
        return Math.sqrt(sumSquares / samples.length);
    }

    private static double[] normalizeVolume(double[] samples) {
        double rms = computeRMS(samples);

        if (rms < 1e-10) {
            log.debug("音量归一化: 音频接近静音，跳过归一化");
            return samples;
        }

        double targetRMS = 0.1;
        double gain = targetRMS / rms;
        gain = Math.min(gain, 5.0);
        gain = Math.max(gain, 0.1);

        double[] normalized = new double[samples.length];
        for (int i = 0; i < samples.length; i++) {
            normalized[i] = Math.max(-1.0, Math.min(1.0, samples[i] * gain));
        }

        double newRms = computeRMS(normalized);
        log.debug("音量归一化: 原RMS={}, 增益={}, 归一化后RMS={}",
            String.format("%.6f", rms), String.format("%.2f", gain), String.format("%.6f", newRms));
        return normalized;
    }

    private static double[] preEmphasis(double[] samples) {
        double[] emphasized = new double[samples.length];
        emphasized[0] = samples[0];
        for (int i = 1; i < samples.length; i++) {
            emphasized[i] = samples[i] - PRE_EMPHASIS * samples[i - 1];
        }
        return emphasized;
    }

    private static double hammingWindow(int n, int N) {
        return 0.54 - 0.46 * Math.cos(2 * Math.PI * n / (N - 1));
    }

    private static List<Integer> detectVoiceFrames(List<Double> energies) {
        List<Integer> voiceIndices = new ArrayList<>();
        if (energies.isEmpty()) return voiceIndices;

        double maxEnergy = 0, sumEnergy = 0;
        for (double e : energies) {
            maxEnergy = Math.max(maxEnergy, e);
            sumEnergy += e;
        }
        double avgEnergy = sumEnergy / energies.size();

        if (maxEnergy < 0.01) {
            log.debug("VAD: 归一化后最大能量{} < 0.01，判定为静音", String.format("%.4f", maxEnergy));
            return voiceIndices;
        }

        double threshold = Math.max(avgEnergy * 1.2, maxEnergy * 0.35);

        for (int i = 0; i < energies.size(); i++) {
            if (energies.get(i) > threshold) {
                voiceIndices.add(i);
            }
        }

        if (voiceIndices.isEmpty()) {
            log.debug("VAD: 未检测到语音帧，返回空列表");
            return voiceIndices;
        }

        int firstVoice = voiceIndices.get(0);
        int lastVoice = voiceIndices.get(voiceIndices.size() - 1);
        int padding = 2;
        int startFrame = Math.max(0, firstVoice - padding);
        int endFrame = Math.min(energies.size() - 1, lastVoice + padding);

        List<Integer> result = new ArrayList<>();
        for (int i = startFrame; i <= endFrame; i++) {
            result.add(i);
        }
        log.debug("VAD: 总帧数={}, 语音帧数={}, 最终帧数={}", energies.size(), voiceIndices.size(), result.size());
        return result;
    }

    private static double[] extractMFCCFeatures(double[] frame) {
        double[] features = new double[NUM_MFCC + 2];
        double[] spectrum = computeFFTSpectrum(frame);
        double[] melEnergies = applyMelFilterBank(spectrum);
        double[] mfcc = computeMFCC(melEnergies);
        System.arraycopy(mfcc, 0, features, 0, NUM_MFCC);

        double energy = 0;
        for (double s : frame) energy += s * s;
        features[NUM_MFCC] = Math.log(energy + 1e-10);

        double zeroCrossingRate = 0;
        for (int i = 1; i < frame.length; i++) {
            if ((frame[i] >= 0 && frame[i - 1] < 0) || (frame[i] < 0 && frame[i - 1] >= 0)) {
                zeroCrossingRate++;
            }
        }
        features[NUM_MFCC + 1] = zeroCrossingRate / frame.length;
        return features;
    }

    private static double[] computeFFTSpectrum(double[] frame) {
        int n = frame.length;
        int fftSize = 1;
        while (fftSize < n) fftSize *= 2;

        double[] real = new double[fftSize];
        double[] imag = new double[fftSize];
        System.arraycopy(frame, 0, real, 0, n);

        for (int len = 2; len <= fftSize; len *= 2) {
            double angle = -2 * Math.PI / len;
            double wReal = Math.cos(angle);
            double wImag = Math.sin(angle);
            for (int i = 0; i < fftSize; i += len) {
                double curReal = 1.0, curImag = 0.0;
                for (int j = 0; j < len / 2; j++) {
                    int u = i + j, v = i + j + len / 2;
                    double tReal = curReal * real[v] - curImag * imag[v];
                    double tImag = curReal * imag[v] + curImag * real[v];
                    real[v] = real[u] - tReal;
                    imag[v] = imag[u] - tImag;
                    real[u] = real[u] + tReal;
                    imag[u] = imag[u] + tImag;
                    double nextReal = curReal * wReal - curImag * wImag;
                    double nextImag = curReal * wImag + curImag * wReal;
                    curReal = nextReal;
                    curImag = nextImag;
                }
            }
        }

        double[] spectrum = new double[fftSize / 2 + 1];
        for (int i = 0; i <= fftSize / 2; i++) {
            spectrum[i] = real[i] * real[i] + imag[i] * imag[i];
        }
        return spectrum;
    }

    private static double[] applyMelFilterBank(double[] spectrum) {
        double lowFreq = 0, highFreq = SAMPLE_RATE / 2.0;
        double lowMel = hzToMel(lowFreq), highMel = hzToMel(highFreq);

        double[] melPoints = new double[NUM_MEL_FILTERS + 2];
        for (int i = 0; i < NUM_MEL_FILTERS + 2; i++) {
            melPoints[i] = lowMel + (highMel - lowMel) * i / (NUM_MEL_FILTERS + 1);
        }

        int[] binPoints = new int[NUM_MEL_FILTERS + 2];
        for (int i = 0; i < NUM_MEL_FILTERS + 2; i++) {
            double freq = melToHz(melPoints[i]);
            binPoints[i] = (int) Math.floor(spectrum.length * freq / SAMPLE_RATE);
        }

        double[] melEnergies = new double[NUM_MEL_FILTERS];
        for (int i = 1; i <= NUM_MEL_FILTERS; i++) {
            int left = binPoints[i - 1], center = binPoints[i], right = binPoints[i + 1];
            double sum = 0;
            for (int j = left; j <= right && j < spectrum.length; j++) {
                double weight = 0;
                if (j >= left && j <= center && center > left) {
                    weight = (double) (j - left) / (center - left);
                } else if (j > center && j <= right && right > center) {
                    weight = (double) (right - j) / (right - center);
                }
                sum += weight * spectrum[j];
            }
            melEnergies[i - 1] = Math.log(sum + 1e-10);
        }
        return melEnergies;
    }

    private static double hzToMel(double hz) { return 2595 * Math.log10(1 + hz / 700); }
    private static double melToHz(double mel) { return 700 * (Math.pow(10, mel / 2595) - 1); }

    private static double[] computeMFCC(double[] melEnergies) {
        double[] mfcc = new double[NUM_MFCC];
        for (int i = 0; i < NUM_MFCC; i++) {
            double sum = 0;
            for (int j = 0; j < melEnergies.length; j++) {
                sum += melEnergies[j] * Math.cos(Math.PI * i * (j + 0.5) / melEnergies.length);
            }
            mfcc[i] = sum;
        }
        return mfcc;
    }

    private static double[][] applyCMVN(double[][] features) {
        if (features.length == 0) return features;
        int numFeatures = features[0].length;
        int cmvnDim = Math.min(NUM_MFCC, numFeatures);

        double[] mean = new double[cmvnDim];
        double[] std = new double[cmvnDim];

        for (double[] frame : features) {
            for (int i = 0; i < cmvnDim; i++) mean[i] += frame[i];
        }
        for (int i = 0; i < cmvnDim; i++) mean[i] /= features.length;

        for (double[] frame : features) {
            for (int i = 0; i < cmvnDim; i++) std[i] += Math.pow(frame[i] - mean[i], 2);
        }
        for (int i = 0; i < cmvnDim; i++) std[i] = Math.sqrt(std[i] / features.length + 1e-10);

        for (double[] frame : features) {
            for (int i = 0; i < cmvnDim; i++) {
                frame[i] = (frame[i] - mean[i]) / std[i];
            }
        }

        log.debug("CMVN归一化完成, 帧数={}, 维度={}, CMVN维度={}", features.length, numFeatures, cmvnDim);
        return features;
    }

    private static String detectAudioFormat(String filePath) throws IOException {
        try (java.io.FileInputStream fis = new java.io.FileInputStream(filePath)) {
            byte[] header = new byte[12];
            int bytesRead = fis.read(header);
            if (bytesRead >= 4) {
                if (header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F') return "wav";
                if (header[0] == 0x1A && header[1] == 0x45 && header[2] == 0xDF && header[3] == 0xA3) return "webm";
                if (header[0] == 0xFF && (header[1] & 0xE0) == 0xE0) return "mp3";
                if (header[0] == 0xFF && (header[1] & 0xF0) == 0xF0) return "aac";
            }
            return "unknown";
        }
    }

    public static double[] extractEnergy(String audioPath) throws UnsupportedAudioFileException, IOException {
        File audioFile = new File(audioPath);
        if (!audioFile.exists()) throw new IOException("音频文件不存在: " + audioPath);

        String actualPath = audioPath;
        String format = detectAudioFormat(audioPath);
        if (!"wav".equals(format)) {
            String convertedPath = audioPath.replaceAll("\\.[^.]+$", "_converted.wav");
            try {
                actualPath = AudioConverter.convertToWav(audioPath, convertedPath);
            } catch (Exception e) {
                throw new IOException("音频格式转换失败: " + e.getMessage(), e);
            }
        }

        AudioInputStream audioInputStream = null;
        AudioInputStream convertedStream = null;
        try {
            audioInputStream = AudioSystem.getAudioInputStream(new File(actualPath));
            AudioFormat formatObj = audioInputStream.getFormat();
            AudioFormat targetFormat = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
            convertedStream = AudioSystem.getAudioInputStream(targetFormat, audioInputStream);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = convertedStream.read(buffer)) != -1) baos.write(buffer, 0, bytesRead);

            byte[] audioData = baos.toByteArray();
            double[] samples = new double[audioData.length / 2];
            for (int i = 0; i < samples.length; i++) {
                samples[i] = ((audioData[i * 2 + 1] << 8) | (audioData[i * 2] & 0xFF)) / 32768.0;
            }

            double rawRms = computeRMS(samples);
            log.debug("extractEnergy: 原始RMS={}", String.format("%.6f", rawRms));

            List<Double> energyList = new ArrayList<>();
            for (int i = 0; i + FRAME_SIZE < samples.length; i += HOP_SIZE) {
                double energy = 0;
                for (int j = 0; j < FRAME_SIZE; j++) {
                    double sample = samples[i + j];
                    energy += sample * sample;
                }
                energyList.add(Math.sqrt(energy / FRAME_SIZE));
            }
            return energyList.stream().mapToDouble(Double::doubleValue).toArray();
        } finally {
            if (convertedStream != null) { try { convertedStream.close(); } catch (IOException e) {} }
            if (audioInputStream != null) { try { audioInputStream.close(); } catch (IOException e) {} }
        }
    }

    public static int getAudioDuration(String audioPath) throws UnsupportedAudioFileException, IOException {
        File file = new File(audioPath);
        AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(file);
        long frames = audioInputStream.getFrameLength();
        float sampleRate = audioInputStream.getFormat().getSampleRate();
        audioInputStream.close();
        return (int) (frames / sampleRate);
    }

    public static boolean hasVoice(String audioPath) throws UnsupportedAudioFileException, IOException {
        double[] energyArray = extractEnergy(audioPath);
        if (energyArray.length == 0) return false;

        double maxEnergy = 0;
        double sumEnergy = 0;
        for (double e : energyArray) {
            sumEnergy += e;
            if (e > maxEnergy) maxEnergy = e;
        }
        double avgEnergy = sumEnergy / energyArray.length;

        if (maxEnergy < 0.01) {
            log.debug("静音检测: 最大能量{} < 0.01，判定为静音", String.format("%.6f", maxEnergy));
            return false;
        }

        double threshold = Math.max(0.02, avgEnergy * 2.0);
        int voiceFrameCount = 0;
        for (double e : energyArray) {
            if (e > threshold) voiceFrameCount++;
        }

        double voiceRatio = (double) voiceFrameCount / energyArray.length;
        boolean hasVoice = voiceRatio > 0.15 && maxEnergy > 0.03;

        log.info("静音检测: 最大能量={}, 平均能量={}, 阈值={}, 语音帧比例={}, 结果={}",
            String.format("%.6f", maxEnergy), String.format("%.6f", avgEnergy),
            String.format("%.6f", threshold),
            String.format("%.2f", voiceRatio),
            hasVoice ? "有语音" : "静音");

        return hasVoice;
    }

    public static boolean isRawAudioSilent(String audioPath) {
        try {
            String actualPath = audioPath;
            String format = detectAudioFormat(audioPath);
            if (!"wav".equals(format)) {
                String convertedPath = audioPath.replaceAll("\\.[^.]+$", "_converted_silence.wav");
                try {
                    actualPath = AudioConverter.convertToWav(audioPath, convertedPath);
                } catch (Exception e) {
                    log.debug("isRawAudioSilent: 音频转换失败，尝试直接读取");
                }
            }

            AudioInputStream audioInputStream = null;
            AudioInputStream convertedStream = null;
            try {
                audioInputStream = AudioSystem.getAudioInputStream(new File(actualPath));
                AudioFormat formatObj = audioInputStream.getFormat();
                AudioFormat targetFormat = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
                if (!AudioSystem.isConversionSupported(targetFormat, formatObj)) {
                    log.debug("isRawAudioSilent: 格式转换不支持，跳过RMS检测");
                    return false;
                }
                convertedStream = AudioSystem.getAudioInputStream(targetFormat, audioInputStream);

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = convertedStream.read(buffer)) != -1) baos.write(buffer, 0, bytesRead);

                byte[] audioData = baos.toByteArray();
                if (audioData.length < FRAME_SIZE * 2) {
                    return true;
                }
                double[] samples = new double[audioData.length / 2];
                for (int i = 0; i < samples.length; i++) {
                    samples[i] = ((audioData[i * 2 + 1] << 8) | (audioData[i * 2] & 0xFF)) / 32768.0;
                }

                double rms = computeRMS(samples);
                log.info("原始音频RMS检测: RMS={}, 阈值={}, 结果={}",
                    String.format("%.6f", rms), SILENCE_RMS_THRESHOLD,
                    rms < SILENCE_RMS_THRESHOLD ? "静音" : "有语音");
                return rms < SILENCE_RMS_THRESHOLD;
            } finally {
                if (convertedStream != null) { try { convertedStream.close(); } catch (IOException e) {} }
                if (audioInputStream != null) { try { audioInputStream.close(); } catch (IOException e) {} }
            }
        } catch (Exception e) {
            log.warn("isRawAudioSilent异常，跳过RMS检测: {}", e.getMessage());
            return false;
        }
    }

    private static final double MIN_F0 = 50.0;
    private static final double MAX_F0 = 500.0;

    public static double[] extractF0(String audioPath) throws UnsupportedAudioFileException, IOException {
        File audioFile = new File(audioPath);
        if (!audioFile.exists()) throw new IOException("音频文件不存在: " + audioPath);

        String actualPath = audioPath;
        String format = detectAudioFormat(audioPath);
        if (!"wav".equals(format)) {
            String convertedPath = audioPath.replaceAll("\\.[^.]+$", "_converted_f0.wav");
            try {
                actualPath = AudioConverter.convertToWav(audioPath, convertedPath);
            } catch (Exception e) {
                throw new IOException("音频格式转换失败: " + e.getMessage(), e);
            }
        }

        AudioInputStream audioInputStream = null;
        AudioInputStream convertedStream = null;
        try {
            audioInputStream = AudioSystem.getAudioInputStream(new File(actualPath));
            AudioFormat formatObj = audioInputStream.getFormat();
            AudioFormat targetFormat = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
            convertedStream = AudioSystem.getAudioInputStream(targetFormat, audioInputStream);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = convertedStream.read(buffer)) != -1) baos.write(buffer, 0, bytesRead);

            byte[] audioData = baos.toByteArray();
            double[] samples = new double[audioData.length / 2];
            for (int i = 0; i < samples.length; i++) {
                samples[i] = ((audioData[i * 2 + 1] << 8) | (audioData[i * 2] & 0xFF)) / 32768.0;
            }

            double rawRms = computeRMS(samples);
            if (rawRms < SILENCE_RMS_THRESHOLD) {
                log.warn("extractF0: 原始RMS={} < {}，判定为静音", String.format("%.6f", rawRms), SILENCE_RMS_THRESHOLD);
                return new double[0];
            }

            samples = normalizeVolume(samples);

            List<Double> f0List = new ArrayList<>();
            int f0FrameSize = FRAME_SIZE * 2;
            for (int i = 0; i + f0FrameSize <= samples.length; i += HOP_SIZE) {
                double[] frame = new double[f0FrameSize];
                for (int j = 0; j < f0FrameSize; j++) {
                    frame[j] = samples[i + j] * hammingWindow(j, f0FrameSize);
                }
                f0List.add(detectF0ByAutocorrelation(frame));
            }

            double[] f0Array = f0List.stream().mapToDouble(Double::doubleValue).toArray();
            f0Array = smoothF0(f0Array);
            log.debug("F0提取完成: 帧数={}, 有效F0帧数={}", f0Array.length, countValidF0(f0Array));
            return f0Array;
        } finally {
            if (convertedStream != null) { try { convertedStream.close(); } catch (IOException e) {} }
            if (audioInputStream != null) { try { audioInputStream.close(); } catch (IOException e) {} }
        }
    }

    private static double detectF0ByAutocorrelation(double[] frame) {
        int n = frame.length;
        double[] autocorr = new double[n];
        for (int lag = 0; lag < n; lag++) {
            double sum = 0;
            for (int i = 0; i < n - lag; i++) sum += frame[i] * frame[i + lag];
            autocorr[lag] = sum;
        }

        int minLag = (int) (SAMPLE_RATE / MAX_F0);
        int maxLag = (int) (SAMPLE_RATE / MIN_F0);
        maxLag = Math.min(maxLag, n - 1);

        int peakLag = minLag;
        double peakValue = autocorr[minLag];
        for (int lag = minLag + 1; lag <= maxLag; lag++) {
            if (autocorr[lag] > peakValue) {
                peakValue = autocorr[lag];
                peakLag = lag;
            }
        }

        double energy = 0;
        for (double s : frame) energy += s * s;
        if (peakValue < energy * 0.3) return 0.0;

        double refinedLag = peakLag;
        if (peakLag > 0 && peakLag < n - 1) {
            double alpha = autocorr[peakLag - 1];
            double beta = autocorr[peakLag];
            double gamma = autocorr[peakLag + 1];
            double denominator = alpha - 2 * beta + gamma;
            if (Math.abs(denominator) > 1e-10) {
                double delta = 0.5 * (alpha - gamma) / denominator;
                delta = Math.max(-0.5, Math.min(0.5, delta));
                refinedLag = peakLag + delta;
            }
        }

        return (double) SAMPLE_RATE / refinedLag;
    }

    private static double[] smoothF0(double[] f0Array) {
        if (f0Array.length < 3) return f0Array;
        double[] smoothed = new double[f0Array.length];
        for (int i = 0; i < f0Array.length; i++) {
            if (f0Array[i] <= 0) { smoothed[i] = 0; continue; }
            int count = 0;
            double sum = 0;
            for (int j = Math.max(0, i - 2); j <= Math.min(f0Array.length - 1, i + 2); j++) {
                if (f0Array[j] > 0) { sum += f0Array[j]; count++; }
            }
            smoothed[i] = count > 0 ? sum / count : 0;
        }
        return smoothed;
    }

    private static int countValidF0(double[] f0Array) {
        int count = 0;
        for (double f0 : f0Array) if (f0 > 0) count++;
        return count;
    }

    public static F0ExtractionResult extractF0WithFrames(String audioPath) throws UnsupportedAudioFileException, IOException {
        File audioFile = new File(audioPath);
        if (!audioFile.exists()) throw new IOException("音频文件不存在: " + audioPath);

        String actualPath = audioPath;
        String format = detectAudioFormat(audioPath);
        if (!"wav".equals(format)) {
            String convertedPath = audioPath.replaceAll("\\.[^.]+$", "_converted_f0.wav");
            try {
                actualPath = AudioConverter.convertToWav(audioPath, convertedPath);
            } catch (Exception e) {
                throw new IOException("音频格式转换失败: " + e.getMessage(), e);
            }
        }

        AudioInputStream audioInputStream = null;
        AudioInputStream convertedStream = null;
        try {
            audioInputStream = AudioSystem.getAudioInputStream(new File(actualPath));
            AudioFormat formatObj = audioInputStream.getFormat();
            AudioFormat targetFormat = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
            convertedStream = AudioSystem.getAudioInputStream(targetFormat, audioInputStream);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = convertedStream.read(buffer)) != -1) baos.write(buffer, 0, bytesRead);

            byte[] audioData = baos.toByteArray();
            double[] samples = new double[audioData.length / 2];
            for (int i = 0; i < samples.length; i++) {
                samples[i] = ((audioData[i * 2 + 1] << 8) | (audioData[i * 2] & 0xFF)) / 32768.0;
            }

            double rawRms = computeRMS(samples);
            if (rawRms < SILENCE_RMS_THRESHOLD) {
                log.warn("extractF0WithFrames: 原始RMS={} < {}，判定为静音，返回空特征",
                    String.format("%.6f", rawRms), SILENCE_RMS_THRESHOLD);
                return new F0ExtractionResult(new double[0][], new double[0]);
            }

            samples = normalizeVolume(samples);
            double[] emphasizedSamples = preEmphasis(samples);

            List<double[]> mfccList = new ArrayList<>();
            List<Double> f0List = new ArrayList<>();
            List<Double> energyList = new ArrayList<>();
            int f0FrameSize = FRAME_SIZE * 2;

            for (int i = 0; i + FRAME_SIZE <= emphasizedSamples.length; i += HOP_SIZE) {
                double[] mfccFrame = new double[FRAME_SIZE];
                double energy = 0;
                for (int j = 0; j < FRAME_SIZE; j++) {
                    mfccFrame[j] = emphasizedSamples[i + j] * hammingWindow(j, FRAME_SIZE);
                    energy += emphasizedSamples[i + j] * emphasizedSamples[i + j];
                }
                energyList.add(Math.sqrt(energy / FRAME_SIZE));
                mfccList.add(extractMFCCFeatures(mfccFrame));

                int f0Start = Math.max(0, i - FRAME_SIZE / 2);
                int f0End = Math.min(samples.length, f0Start + f0FrameSize);
                if (f0End - f0Start >= f0FrameSize) {
                    double[] f0Frame = new double[f0FrameSize];
                    for (int j = 0; j < f0FrameSize; j++) {
                        f0Frame[j] = samples[f0Start + j] * hammingWindow(j, f0FrameSize);
                    }
                    f0List.add(detectF0ByAutocorrelation(f0Frame));
                } else {
                    f0List.add(0.0);
                }
            }

            List<Integer> voiceFrameIndices = detectVoiceFrames(energyList);
            if (voiceFrameIndices.isEmpty()) {
                log.debug("VAD检测: 未检测到语音帧，返回空特征");
                return new F0ExtractionResult(new double[0][], new double[0]);
            }
            log.debug("VAD检测: 总帧数={}, 语音帧数={}", mfccList.size(), voiceFrameIndices.size());

            List<double[]> filteredMfccList = new ArrayList<>();
            List<Double> filteredF0List = new ArrayList<>();
            for (int idx : voiceFrameIndices) {
                filteredMfccList.add(mfccList.get(idx));
                filteredF0List.add(f0List.get(idx));
            }

            double[][] mfccFeatures = filteredMfccList.toArray(new double[0][]);
            mfccFeatures = applyCMVN(mfccFeatures);
            double[] f0Features = filteredF0List.stream().mapToDouble(Double::doubleValue).toArray();
            f0Features = smoothF0(f0Features);

            log.debug("特征提取完成: 帧数={}, 有效F0帧数={}", f0Features.length, countValidF0(f0Features));
            return new F0ExtractionResult(mfccFeatures, f0Features);
        } finally {
            if (convertedStream != null) { try { convertedStream.close(); } catch (IOException e) {} }
            if (audioInputStream != null) { try { audioInputStream.close(); } catch (IOException e) {} }
        }
    }

    public static class F0ExtractionResult {
        public final double[][] mfccFeatures;
        public final double[] f0Features;
        public F0ExtractionResult(double[][] mfccFeatures, double[] f0Features) {
            this.mfccFeatures = mfccFeatures;
            this.f0Features = f0Features;
        }
    }

    public static int calculateFluencyScore(String audioPath) {
        try {
            double[] energy = extractEnergy(audioPath);
            if (energy.length == 0) return 50;

            double avgEnergy = Arrays.stream(energy).average().orElse(0);
            double threshold = Math.max(0.02, avgEnergy * 1.5);

            int pauseCount = 0;
            boolean inPause = false;
            int voiceFrames = 0;
            int totalFrames = energy.length;

            for (double e : energy) {
                if (e > threshold) {
                    voiceFrames++;
                    if (inPause) {
                        pauseCount++;
                        inPause = false;
                    }
                } else {
                    inPause = true;
                }
            }

            double voiceRatio = (double) voiceFrames / totalFrames;
            double pauseRatio = (double) pauseCount / Math.max(1, voiceFrames);

            int rhythmScore = (int) Math.max(0, Math.min(100, 100 - pauseCount * 8));
            int continuityScore = (int) Math.max(0, Math.min(100, voiceRatio * 150));
            int smoothnessScore = (int) Math.max(0, Math.min(100, 100 - pauseRatio * 200));

            int fluencyScore = (int) (rhythmScore * 0.4 + continuityScore * 0.35 + smoothnessScore * 0.25);
            return Math.max(10, Math.min(100, fluencyScore));
        } catch (Exception e) {
            log.warn("流利度计算失败: {}", e.getMessage());
            return 60;
        }
    }
}
