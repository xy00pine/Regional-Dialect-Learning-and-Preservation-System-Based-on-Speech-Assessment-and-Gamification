package com.dialect.service.impl;

import com.dialect.service.TextAccuracyService;
import org.springframework.stereotype.Service;

@Service
public class TextAccuracyServiceImpl implements TextAccuracyService {

    @Override
    public int calculateTextAccuracy(String recognized, String target) {
        String r = recognized.replaceAll("[，。！？、；：\u201c\u201d\u2018\u2019\uff08\uff09\\s]", "");
        String t = target.replaceAll("[，。！？、；：\u201c\u201d\u2018\u2019\uff08\uff09\\s]", "");

        if (t.isEmpty()) return 0;
        if (r.isEmpty()) return 0;
        if (r.equals(t)) return 100;

        int m = r.length();
        int n = t.length();
        int[][] dp = new int[m + 1][n + 1];

        for (int i = 0; i <= m; i++) dp[i][0] = i;
        for (int j = 0; j <= n; j++) dp[0][j] = j;

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (r.charAt(i - 1) == t.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1];
                } else {
                    dp[i][j] = 1 + Math.min(dp[i - 1][j - 1], Math.min(dp[i - 1][j], dp[i][j - 1]));
                }
            }
        }

        int editDistance = dp[m][n];
        int accuracy = (int)((1.0 - (double) editDistance / Math.max(m, n)) * 100);
        return Math.max(0, Math.min(100, accuracy));
    }
}
