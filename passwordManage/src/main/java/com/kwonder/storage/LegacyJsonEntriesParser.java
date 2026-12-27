package com.kwonder.storage;

import com.kwonder.model.PasswordEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * 解析旧版保险库解密后的 JSON 数组（与 {@link com.kwonder.PasswordManagerV2} 原逻辑一致）。
 */
final class LegacyJsonEntriesParser {

    private LegacyJsonEntriesParser() {
    }

    static List<PasswordEntry> parse(String json) {
        List<PasswordEntry> list = new ArrayList<>();
        json = json.trim();
        if (!json.startsWith("[") || !json.endsWith("]")) {
            return list;
        }
        json = json.substring(1, json.length() - 1);

        int braceCount = 0;
        StringBuilder currentEntry = new StringBuilder();

        for (char c : json.toCharArray()) {
            if (c == '{') {
                braceCount++;
            } else if (c == '}') {
                braceCount--;
            }

            currentEntry.append(c);

            if (braceCount == 0 && currentEntry.toString().trim().endsWith("}")) {
                String entryJson = currentEntry.toString().trim();
                if (entryJson.endsWith(",")) {
                    entryJson = entryJson.substring(0, entryJson.length() - 1);
                }
                while (entryJson.startsWith(",")) {
                    entryJson = entryJson.substring(1).trim();
                }

                PasswordEntry entry = PasswordEntry.fromJson(entryJson);
                if (entry != null) {
                    list.add(entry);
                }

                currentEntry.setLength(0);
            }
        }
        return list;
    }
}
