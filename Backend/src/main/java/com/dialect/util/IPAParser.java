package com.dialect.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class IPAParser {
    
    private static final Pattern PHONEME_PATTERN = Pattern.compile(
        "([a-zāēīōūáéíóúǎěǐǒǔàèìòùâêîôûäëïöüṣṭḍṇḷñŋʔθðʃʒçʎʝɣχʁħʕɦʋɹɻjɰlɾrʍʎʎʏɸβθðʃʒʈɖɳɽʂʐɟɡɢɴʔʡɕʑɻɭɺɧtsdzʈʂɖʐtɕdʑpfbcɟɡkqɢʔmɱnɳɲŋɴʙʀɾɽlɫɭɺʎʟjɥɰʍʋɹɻʁħʕɦɦθðʃʒʂʐçʝɣχʁħʕɦɕʑɬɮʋɹɻjɰlɾrʍʎʎʏɸβθðʃʒʈɖɳɽʂʐɟɡɢɴʔʡɕʑɻɭɺɧ]+)(\\d+)"
    );
    
    private static final Map<String, String> PHONEME_DESCRIPTIONS = new HashMap<>();
    private static final Map<String, String> DIALECT_FEATURES = new HashMap<>();
    
    static {
        PHONEME_DESCRIPTIONS.put("p", "双唇清塞音，双唇紧闭后突然张开");
        PHONEME_DESCRIPTIONS.put("ph", "双唇送气清塞音，像吹灭蜡烛一样送气");
        PHONEME_DESCRIPTIONS.put("m", "双唇鼻音，闭嘴用鼻子发音");
        PHONEME_DESCRIPTIONS.put("f", "唇齿擦音，上齿轻触下唇");
        PHONEME_DESCRIPTIONS.put("t", "舌尖中清塞音，舌尖抵住上齿龈");
        PHONEME_DESCRIPTIONS.put("th", "舌尖送气清塞音，舌尖用力送气");
        PHONEME_DESCRIPTIONS.put("n", "舌尖中鼻音，舌尖抵住上齿龈用鼻子发音");
        PHONEME_DESCRIPTIONS.put("l", "舌尖边音，舌尖抵住上齿龈气流从两侧流出");
        PHONEME_DESCRIPTIONS.put("k", "舌面后清塞音，舌根抵住软腭");
        PHONEME_DESCRIPTIONS.put("kh", "舌面后送气清塞音，舌根用力送气");
        PHONEME_DESCRIPTIONS.put("ŋ", "舌面后鼻音，舌根抵住软腭用鼻子发音");
        PHONEME_DESCRIPTIONS.put("x", "舌面后擦音，舌根接近软腭形成缝隙");
        PHONEME_DESCRIPTIONS.put("ɕ", "舌面前擦音，舌面前部接近硬腭");
        PHONEME_DESCRIPTIONS.put("tɕ", "舌面前塞擦音，舌面前部抵住硬腭");
        PHONEME_DESCRIPTIONS.put("tɕh", "舌面前送气塞擦音，舌面前用力送气");
        PHONEME_DESCRIPTIONS.put("ʂ", "翘舌擦音，舌尖翘起接近硬腭");
        PHONEME_DESCRIPTIONS.put("ʈʂ", "翘舌塞擦音，舌尖翘起抵住硬腭");
        PHONEME_DESCRIPTIONS.put("ʈʂh", "翘舌送气塞擦音，翘舌用力送气");
        PHONEME_DESCRIPTIONS.put("ʐ", "翘舌浊擦音，舌尖翘起声带振动");
        PHONEME_DESCRIPTIONS.put("ts", "舌尖前塞擦音，舌尖抵住上齿背");
        PHONEME_DESCRIPTIONS.put("tsh", "舌尖前送气塞擦音，舌尖用力送气");
        PHONEME_DESCRIPTIONS.put("s", "舌尖前擦音，舌尖接近上齿背");
        
        DIALECT_FEATURES.put("henan", "河南话特点：中音较多，儿化音明显，部分字声调与普通话不同");
        DIALECT_FEATURES.put("sichuan", "四川话特点：n/l不分，平翘舌不分，声调偏低");
        DIALECT_FEATURES.put("wuyu", "吴语特点：浊音丰富，声调复杂，有入声");
        DIALECT_FEATURES.put("yueyu", "粤语特点：九声六调，入声字多，韵母丰富");
    }
    
    public static class Phoneme {
        private String text;
        private int tone;
        private boolean aspirated;
        private boolean retroflex;
        private boolean nasal;
        private boolean voiced;
        private String place;
        private String manner;
        private String description;
        
        public Phoneme(String text, int tone) {
            this.text = text;
            this.tone = tone;
            this.aspirated = detectAspiration(text);
            this.retroflex = detectRetroflex(text);
            this.nasal = detectNasal(text);
            this.voiced = detectVoiced(text);
            this.place = detectPlace(text);
            this.manner = detectManner(text);
            this.description = PHONEME_DESCRIPTIONS.getOrDefault(text, "");
        }
        
        private boolean detectAspiration(String text) {
            return text.contains("h") && text.length() > 1;
        }
        
        private boolean detectRetroflex(String text) {
            return text.contains("ṣ") || text.contains("ṭ") || 
                   text.contains("ḍ") || text.contains("ɳ") ||
                   text.contains("ʂ") || text.contains("ʐ") ||
                   text.contains("ʈ") || text.contains("ɖ") ||
                   text.contains("ʈʂ") || text.contains("ʐ");
        }
        
        private boolean detectNasal(String text) {
            return text.matches(".*[mMnNŋÑ].*");
        }
        
        private boolean detectVoiced(String text) {
            return text.matches(".*[bdgzvðʒʐɟɡ].*");
        }
        
        private String detectPlace(String text) {
            if (text.matches(".*[pbm].*")) return "bilabial";
            if (text.matches(".*[fv].*")) return "labiodental";
            if (text.matches(".*[tdnsl].*")) return "alveolar";
            if (text.matches(".*[kɡŋx].*")) return "velar";
            if (text.matches(".*[ɕʑ].*")) return "palatal";
            if (text.matches(".*[ʈɖɳʂʐ].*")) return "retroflex";
            return "unknown";
        }
        
        private String detectManner(String text) {
            if (text.matches(".*[pbtdkɡ].*") && !text.contains("h")) return "stop";
            if (text.matches(".*[pbtdkɡ].*h.*")) return "aspirated_stop";
            if (text.matches(".*[fvszxɕʂ].*")) return "fricative";
            if (text.matches(".*[mnŋ].*")) return "nasal";
            if (text.matches(".*[l].*")) return "lateral";
            if (text.matches(".*[rʐ].*")) return "approximant";
            if (text.matches(".*ts.*|.*tɕ.*|.*ʈʂ.*")) return "affricate";
            return "unknown";
        }
        
        public String getText() { return text; }
        public int getTone() { return tone; }
        public boolean isAspirated() { return aspirated; }
        public boolean isRetroflex() { return retroflex; }
        public boolean isNasal() { return nasal; }
        public boolean isVoiced() { return voiced; }
        public String getPlace() { return place; }
        public String getManner() { return manner; }
        public String getDescription() { return description; }
        
        @Override
        public String toString() {
            return String.format("Phoneme{text=%s, tone=%d, aspirated=%s, retroflex=%s, nasal=%s}", 
                text, tone, aspirated, retroflex, nasal);
        }
    }
    
    public static List<Phoneme> parse(String ipaText) {
        List<Phoneme> phonemes = new ArrayList<>();
        if (ipaText == null || ipaText.isEmpty()) {
            return phonemes;
        }
        
        Matcher matcher = PHONEME_PATTERN.matcher(ipaText);
        while (matcher.find()) {
            String phonemeText = matcher.group(1);
            int tone = 0;
            try {
                tone = Integer.parseInt(matcher.group(2));
            } catch (NumberFormatException e) {
                tone = 0;
            }
            phonemes.add(new Phoneme(phonemeText, tone));
        }
        
        return phonemes;
    }
    
    public static int countPhonemes(String ipaText) {
        return parse(ipaText).size();
    }
    
    public static String getToneDescription(int tone) {
        int toneBase = tone / 10;
        switch (toneBase) {
            case 5: return "高降调(第4声)，从高音快速下降，像叹气";
            case 4: return "高降调(第4声)，从高音快速下降";
            case 3: return "中调(第3声)，先降后升，像惊讶";
            case 2: return "升调(第2声)，从低到高，像提问";
            case 1: return "高平调(第1声)，保持高音平稳";
            default: return "特殊声调";
        }
    }
    
    public static String getDialectFeature(String dialect) {
        return DIALECT_FEATURES.getOrDefault(dialect, "");
    }
    
    public static String generateDetailedFeedback(Phoneme target, Phoneme user, int index) {
        StringBuilder feedback = new StringBuilder();
        
        if (target.tone != user.tone && target.tone > 0) {
            feedback.append(String.format("声调应为%s，", getToneDescription(target.tone)));
        }
        
        if (target.aspirated && !user.aspirated) {
            feedback.append("送气不足，要用力呼气像吹灭蜡烛；");
        }
        
        if (!target.aspirated && user.aspirated) {
            feedback.append("送气过多，这个音不需要强送气；");
        }
        
        if (target.retroflex && !user.retroflex) {
            feedback.append("卷舌不够，舌尖要翘起来抵住上颚；");
        }
        
        if (!target.retroflex && user.retroflex) {
            feedback.append("卷舌过度，舌尖放平即可；");
        }
        
        if (!target.text.equals(user.text) && !target.description.isEmpty()) {
            feedback.append(String.format("发音要点：%s；", target.description));
        }
        
        return feedback.toString();
    }
    
    public static double calculateIpaSimilarity(String ipa1, String ipa2) {
        if (ipa1 == null || ipa2 == null) return 0.0;
        
        List<Phoneme> p1 = parse(ipa1);
        List<Phoneme> p2 = parse(ipa2);
        
        if (p1.isEmpty() || p2.isEmpty()) return 0.0;
        
        int minLen = Math.min(p1.size(), p2.size());
        int matchCount = 0;
        
        for (int i = 0; i < minLen; i++) {
            Phoneme ph1 = p1.get(i);
            Phoneme ph2 = p2.get(i);
            
            if (ph1.text.equals(ph2.text)) {
                matchCount += 2;
            } else if (ph1.place.equals(ph2.place)) {
                matchCount += 1;
            }
            
            if (ph1.tone == ph2.tone) {
                matchCount += 1;
            }
            
            if (ph1.aspirated == ph2.aspirated) {
                matchCount += 1;
            }
        }
        
        int maxPossibleScore = minLen * 4;
        return (double) matchCount / maxPossibleScore;
    }
    
    public static String generateFeedback(List<Phoneme> targetPhonemes, List<Phoneme> userPhonemes) {
        StringBuilder feedback = new StringBuilder();
        
        int minLen = Math.min(targetPhonemes.size(), userPhonemes.size());
        
        for (int i = 0; i < minLen; i++) {
            Phoneme target = targetPhonemes.get(i);
            Phoneme user = userPhonemes.get(i);
            
            String detailed = generateDetailedFeedback(target, user, i);
            if (!detailed.isEmpty()) {
                feedback.append(String.format("第%d字：%s", i + 1, detailed));
            }
        }
        
        if (targetPhonemes.size() > userPhonemes.size()) {
            feedback.append(String.format("缺少%d个字的发音；", targetPhonemes.size() - userPhonemes.size()));
        }
        
        if (userPhonemes.size() > targetPhonemes.size()) {
            feedback.append(String.format("多发了%d个字；", userPhonemes.size() - targetPhonemes.size()));
        }
        
        if (feedback.length() == 0) {
            return "发音很标准！继续保持！";
        }
        
        String result = feedback.toString();
        if (result.endsWith("；")) {
            result = result.substring(0, result.length() - 1);
        }
        
        return result;
    }
}
