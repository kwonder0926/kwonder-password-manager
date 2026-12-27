package com.kwonder.util;

import com.kwonder.model.EntryType;
import com.kwonder.model.PasswordEntry;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 密码健康度体检引擎：检测弱密码、重复密码与超过 180 天未更新的条目。
 * 注意：{@link EntryType#API_KEY} 跳过弱密码与超期检测。
 */
public final class SecurityHealthChecker {
    public static final long STALE_DAYS_THRESHOLD = 180L;
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private SecurityHealthChecker() {
    }

    public record DuplicateIssue(int groupIndex, int groupSize, PasswordEntry entry) {
    }

    public record StaleIssue(PasswordEntry entry, long daysSinceModified) {
    }

    public record HealthReport(
            int score,
            List<PasswordEntry> weakEntries,
            List<DuplicateIssue> duplicateIssues,
            int duplicateGroupCount,
            List<StaleIssue> staleEntries
    ) {
        public int totalIssueCount() {
            return weakEntries.size() + duplicateIssues.size() + staleEntries.size();
        }
    }

    public static HealthReport analyze(List<PasswordEntry> entries) {
        return analyze(entries, LocalDateTime.now());
    }

    public static HealthReport analyze(List<PasswordEntry> entries, LocalDateTime now) {
        List<PasswordEntry> weakEntries = new ArrayList<>();
        Map<String, List<PasswordEntry>> byPassword = new LinkedHashMap<>();
        List<StaleIssue> staleEntries = new ArrayList<>();

        if (entries != null) {
            for (PasswordEntry entry : entries) {
                if (entry == null) {
                    continue;
                }
                String password = entry.getPassword() == null ? "" : entry.getPassword();
                boolean isApiKey = entry.getEntryType() == EntryType.API_KEY;

                // 重复密码检测（所有非空密码参与分组）
                if (!password.isEmpty()) {
                    byPassword.computeIfAbsent(password, k -> new ArrayList<>()).add(entry);
                }

                // API_KEY 类型跳过弱密码与长期未更新检测
                if (isApiKey) {
                    continue;
                }

                // 弱密码检测
                if (!password.isEmpty()
                        && "弱".equals(PasswordGeneratorUtil.evaluatePasswordStrength(password))) {
                    weakEntries.add(entry);
                }

                // 长期未更新检测（> 180 天）
                long days = daysSince(entry.getModifiedTime(), now);
                if (days > STALE_DAYS_THRESHOLD) {
                    staleEntries.add(new StaleIssue(entry, days));
                }
            }
        }

        List<DuplicateIssue> duplicateIssues = new ArrayList<>();
        int duplicateGroupCount = 0;
        for (List<PasswordEntry> group : byPassword.values()) {
            if (group.size() >= 2) {
                duplicateGroupCount++;
                for (PasswordEntry entry : group) {
                    duplicateIssues.add(new DuplicateIssue(duplicateGroupCount, group.size(), entry));
                }
            }
        }

        int score = calculateScore(weakEntries.size(), duplicateGroupCount, duplicateIssues.size(), staleEntries.size());
        return new HealthReport(score, weakEntries, duplicateIssues, duplicateGroupCount, staleEntries);
    }

    private static int calculateScore(int weakCount, int dupGroups, int dupEntries, int staleCount) {
        int penalty = weakCount * 10
                + dupGroups * 8
                + Math.max(0, dupEntries - dupGroups) * 3
                + staleCount * 4;
        return Math.max(0, Math.min(100, 100 - penalty));
    }

    private static long daysSince(String timestamp, LocalDateTime now) {
        if (timestamp == null || timestamp.isBlank() || now == null) {
            return -1L;
        }
        try {
            LocalDateTime modified = LocalDateTime.parse(timestamp.trim(), TS_FORMAT);
            return Math.max(0L, ChronoUnit.DAYS.between(modified, now));
        } catch (Exception ignored) {
            return -1L;
        }
    }
}
