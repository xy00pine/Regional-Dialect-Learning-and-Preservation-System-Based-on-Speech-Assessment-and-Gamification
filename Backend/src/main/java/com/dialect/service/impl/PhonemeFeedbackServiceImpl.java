package com.dialect.service.impl;

import com.dialect.dto.PronunciationResultVO;
import com.dialect.dto.PronunciationResultVO.PhonemeFeedback;
import com.dialect.service.PhonemeFeedbackService;
import com.dialect.util.IPAParser;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class PhonemeFeedbackServiceImpl implements PhonemeFeedbackService {

    @Override
    public List<PhonemeFeedback> generateFeedbacks(String ipaText, int score, int mfccScore, int f0Score) {
        List<PhonemeFeedback> feedbacks = new ArrayList<>();
        List<IPAParser.Phoneme> phonemes = IPAParser.parse(ipaText);

        if (phonemes.isEmpty()) {
            return feedbacks;
        }

        for (int i = 0; i < phonemes.size() && i < 10; i++) {
            IPAParser.Phoneme p = phonemes.get(i);
            PronunciationResultVO.PhonemeFeedback pf = new PronunciationResultVO.PhonemeFeedback();
            pf.setIndex(i);
            pf.setPhoneme(p.getText());
            pf.setTargetTone(p.getTone());
            pf.setTargetToneName(IPAParser.getToneDescription(p.getTone()));
            pf.setPhonemeDescription(p.getDescription());

            StringBuilder suggestion = new StringBuilder();
            StringBuilder tip = new StringBuilder();

            if (p.getTone() > 0 && f0Score < 80) {
                pf.setToneCorrect(false);
                suggestion.append(IPAParser.getToneDescription(p.getTone()));
            } else {
                pf.setToneCorrect(true);
            }

            if (p.isAspirated() && mfccScore < 75) {
                pf.setAspiratedCorrect(false);
                if (suggestion.length() > 0) suggestion.append("；");
                suggestion.append("送气不足");
                tip.append("用力呼气，像吹灭蜡烛一样");
            } else {
                pf.setAspiratedCorrect(true);
            }

            if (p.isRetroflex() && mfccScore < 75) {
                pf.setRetroflexCorrect(false);
                if (suggestion.length() > 0) suggestion.append("；");
                suggestion.append("卷舌不够");
                if (tip.length() > 0) tip.append("；");
                tip.append("舌尖翘起抵住上颚");
            } else {
                pf.setRetroflexCorrect(true);
            }

            if (!p.getDescription().isEmpty() && mfccScore < 70) {
                if (tip.length() > 0) tip.append("；");
                tip.append(p.getDescription());
            }

            if (suggestion.length() > 0) {
                pf.setSuggestion(suggestion.toString());
            }
            if (tip.length() > 0) {
                pf.setPronunciationTip(tip.toString());
            }

            feedbacks.add(pf);
        }

        return feedbacks;
    }
}
