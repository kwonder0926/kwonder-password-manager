package com.kwonder.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 密码条目模型类（向后兼容旧版 JSON 与 SQLite 记录）。
 */
public class PasswordEntry {
    public static final String DEFAULT_CATEGORY = "未分类";
    public static final int MAX_HISTORY_SIZE = 20;
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 持久化主键，用于列表中唯一定位一条记录（与网站名是否为空无关） */
    private long id;
    private EntryType entryType;
    private String category;
    private boolean favorite;
    private String site;
    private String url;
    private String username;
    private String password;
    private String notes;
    private String createdTime;
    private String modifiedTime;
    private List<CustomField> customFields;
    /** 历史密码，最新一条在 index 0（仅保存被替换掉的非空旧密码） */
    private List<PasswordHistory> history;

    public PasswordEntry(String site, String url, String username, String password, String notes) {
        this(EntryType.WEBSITE, DEFAULT_CATEGORY, false, site, url, username, password, notes, List.of());
    }

    public PasswordEntry(EntryType entryType, String category, boolean favorite,
                         String site, String url, String username, String password,
                         String notes, List<CustomField> customFields) {
        this.id = 0;
        this.entryType = entryType == null ? EntryType.WEBSITE : entryType;
        this.category = normalizeCategory(category);
        this.favorite = favorite;
        this.site = site == null ? "" : site;
        this.url = url == null ? "" : url;
        this.username = username == null ? "" : username;
        this.password = password == null ? "" : password;
        this.notes = notes == null ? "" : notes;
        this.createdTime = getCurrentTimestamp();
        this.modifiedTime = this.createdTime;
        this.customFields = copyCustomFields(customFields);
        this.history = new ArrayList<>();
    }

    /**
     * 从持久化层还原条目（兼容旧版不带新字段的调用）。
     */
    public static PasswordEntry restore(long id, String site, String url, String username, String password,
                                        String notes, String createdTime, String modifiedTime,
                                        List<PasswordHistory> history) {
        return restore(id, EntryType.WEBSITE, DEFAULT_CATEGORY, false,
                site, url, username, password, notes, createdTime, modifiedTime,
                List.of(), history);
    }

    /**
     * 从持久化层完整还原条目（不重新生成时间戳；历史列表保持传入顺序）。
     */
    public static PasswordEntry restore(long id, EntryType entryType, String category, boolean favorite,
                                        String site, String url, String username, String password,
                                        String notes, String createdTime, String modifiedTime,
                                        List<CustomField> customFields,
                                        List<PasswordHistory> history) {
        PasswordEntry e = new PasswordEntry(
                entryType, category, favorite,
                site, url, username, password, notes, customFields
        );
        e.setId(id);
        e.setTimestamps(createdTime, modifiedTime);
        e.history.clear();
        if (history != null && !history.isEmpty()) {
            int limit = Math.min(history.size(), MAX_HISTORY_SIZE);
            for (int i = 0; i < limit; i++) {
                e.history.add(history.get(i));
            }
        }
        return e;
    }

    public void update(String site, String url, String username, String password, String notes) {
        update(this.entryType, this.category, this.favorite,
                site, url, username, password, notes, this.customFields);
    }

    /**
     * 更新条目内容。
     *
     * @return true 表示本次新密码与更新前最近一条历史密码相同（仍允许保存，供 UI 轻量提示）
     */
    public boolean update(EntryType entryType, String category, boolean favorite,
                          String site, String url, String username, String password,
                          String notes, List<CustomField> customFields) {
        String safeNewPassword = password == null ? "" : password;
        String oldPassword = this.password == null ? "" : this.password;
        boolean matchesLastHistory = !safeNewPassword.isEmpty()
                && !oldPassword.equals(safeNewPassword)
                && !this.history.isEmpty()
                && safeNewPassword.equals(this.history.get(0).getPassword());

        this.entryType = entryType == null ? EntryType.WEBSITE : entryType;
        this.category = normalizeCategory(category);
        this.favorite = favorite;
        this.site = site == null ? "" : site;
        this.url = url == null ? "" : url;
        this.username = username == null ? "" : username;

        if (!oldPassword.equals(safeNewPassword)) {
            if (!oldPassword.isEmpty()) {
                this.history.add(0, new PasswordHistory(getCurrentTimestamp(), oldPassword));
                while (this.history.size() > MAX_HISTORY_SIZE) {
                    this.history.remove(this.history.size() - 1);
                }
            }
            this.password = safeNewPassword;
        }

        this.notes = notes == null ? "" : notes;
        this.customFields = copyCustomFields(customFields);
        this.modifiedTime = getCurrentTimestamp();
        return matchesLastHistory;
    }

    public static String normalizeCategory(String category) {
        if (category == null) {
            return DEFAULT_CATEGORY;
        }
        String trimmed = category.trim();
        return trimmed.isEmpty() ? DEFAULT_CATEGORY : trimmed;
    }

    private static List<CustomField> copyCustomFields(List<CustomField> fields) {
        List<CustomField> result = new ArrayList<>();
        if (fields == null) {
            return result;
        }
        for (CustomField field : fields) {
            if (field == null) {
                continue;
            }
            String n = field.getName() == null ? "" : field.getName().trim();
            String v = field.getValue() == null ? "" : field.getValue();
            if (!n.isEmpty() || !v.isEmpty()) {
                result.add(new CustomField(n, v, field.isSensitive()));
            }
        }
        return result;
    }

    private String getCurrentTimestamp() {
        return LocalDateTime.now().format(TS_FORMAT);
    }

    /**
     * 导入或旧数据还原时，文本时间字段可能错位或被写成非时间内容。
     * 非法创建时间回退到修改时间，非法修改时间回退到当前时间。
     */
    public void setTimestamps(String createdTime, String modifiedTime) {
        String safeModified = normalizeTimestamp(modifiedTime);
        String safeCreated = normalizeTimestamp(createdTime);
        if (safeModified == null) {
            safeModified = safeCreated != null ? safeCreated : getCurrentTimestamp();
        }
        if (safeCreated == null) {
            safeCreated = safeModified;
        }
        this.createdTime = safeCreated;
        this.modifiedTime = safeModified;
    }

    private static String normalizeTimestamp(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            LocalDateTime.parse(trimmed, TS_FORMAT);
            return trimmed;
        } catch (Exception ignored) {
            return null;
        }
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("  {\n");
        sb.append("    \"id\": \"").append(id).append("\",\n");
        sb.append("    \"entryType\": \"").append(escapeJson(entryType.getPersistedValue())).append("\",\n");
        sb.append("    \"category\": \"").append(escapeJson(category)).append("\",\n");
        sb.append("    \"favorite\": \"").append(favorite).append("\",\n");
        sb.append("    \"site\": \"").append(escapeJson(site)).append("\",\n");
        sb.append("    \"url\": \"").append(escapeJson(url)).append("\",\n");
        sb.append("    \"username\": \"").append(escapeJson(username)).append("\",\n");
        sb.append("    \"password\": \"").append(escapeJson(password)).append("\",\n");
        sb.append("    \"notes\": \"").append(escapeJson(notes)).append("\",\n");
        sb.append("    \"createdTime\": \"").append(createdTime).append("\",\n");
        sb.append("    \"modifiedTime\": \"").append(modifiedTime).append("\",\n");
        sb.append("    \"customFields\": [\n");
        for (int i = 0; i < customFields.size(); i++) {
            if (i > 0) sb.append(",\n");
            CustomField f = customFields.get(i);
            sb.append("      {\n");
            sb.append("        \"name\": \"").append(escapeJson(f.getName())).append("\",\n");
            sb.append("        \"value\": \"").append(escapeJson(f.getValue())).append("\",\n");
            sb.append("        \"sensitive\": \"").append(f.isSensitive()).append("\"\n");
            sb.append("      }");
        }
        sb.append("\n    ],\n");
        sb.append("    \"history\": [\n");

        for (int i = 0; i < history.size(); i++) {
            if (i > 0) sb.append(",\n");
            sb.append("      {\n");
            sb.append("        \"timestamp\": \"").append(history.get(i).getTimestamp()).append("\",\n");
            sb.append("        \"password\": \"").append(escapeJson(history.get(i).getPassword())).append("\"\n");
            sb.append("      }");
        }

        sb.append("\n    ]\n");
        sb.append("  }");

        return sb.toString();
    }

    public static PasswordEntry fromJson(String json) {
        try {
            Map<String, String> values = parseJsonObject(json);

            PasswordEntry entry = new PasswordEntry(
                    EntryType.fromPersisted(values.get("entryType")),
                    values.get("category"),
                    Boolean.parseBoolean(values.get("favorite")),
                    values.get("site"),
                    values.get("url"),
                    values.get("username"),
                    values.get("password"),
                    values.get("notes"),
                    parseCustomFieldsFromJson(values.get("customFields"))
            );

            String idStr = values.get("id");
            if (idStr != null && !idStr.isEmpty()) {
                try {
                    entry.setId(Long.parseLong(idStr.trim()));
                } catch (NumberFormatException ignored) {
                    entry.setId(0);
                }
            }

            entry.setTimestamps(values.get("createdTime"), values.get("modifiedTime"));

            String historyJson = values.get("history");
            if (historyJson == null) {
                historyJson = values.get("passwordHistory");
            }
            if (historyJson != null) {
                entry.history = parseHistoryFromJson(historyJson);
            }

            return entry;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private static Map<String, String> parseJsonObject(String json) {
        Map<String, String> result = new HashMap<>();
        json = json.trim();
        if (json.startsWith("{") && json.endsWith("}")) {
            json = json.substring(1, json.length() - 1);

            boolean inQuotes = false;
            boolean escaped = false;
            int depth = 0;
            StringBuilder currentToken = new StringBuilder();
            String key = null;
            boolean expectingValue = false;

            for (int i = 0; i < json.length(); i++) {
                char c = json.charAt(i);

                if (escaped) {
                    currentToken.append(c);
                    escaped = false;
                    continue;
                }
                if (c == '\\') {
                    escaped = true;
                    currentToken.append(c);
                    continue;
                }

                if (c == '"') {
                    inQuotes = !inQuotes;
                    currentToken.append(c);
                    continue;
                }

                if (inQuotes) {
                    currentToken.append(c);
                    continue;
                }

                if (c == '[' || c == '{') {
                    depth++;
                    currentToken.append(c);
                } else if (c == ']' || c == '}') {
                    depth--;
                    currentToken.append(c);

                    if (depth == 0 && ("history".equals(key)
                            || "passwordHistory".equals(key)
                            || "customFields".equals(key))) {
                        String value = currentToken.toString().trim();
                        result.put(key, value);
                        key = null;
                        expectingValue = false;
                        currentToken.setLength(0);
                    }
                } else if (c == ':' && depth == 0) {
                    if (!expectingValue) {
                        String rawKey = currentToken.toString().trim();
                        if (rawKey.startsWith("\"") && rawKey.endsWith("\"")) {
                            key = rawKey.substring(1, rawKey.length() - 1);
                        } else {
                            key = rawKey;
                        }
                        expectingValue = true;
                        currentToken.setLength(0);
                    } else {
                        currentToken.append(c);
                    }
                } else if (c == ',' && depth == 0) {
                    if (expectingValue && key != null) {
                        String value = processValue(currentToken.toString().trim());
                        result.put(key, value);
                        key = null;
                        expectingValue = false;
                    }
                    currentToken.setLength(0);
                } else if (!Character.isWhitespace(c) || currentToken.length() > 0) {
                    currentToken.append(c);
                }
            }

            if (expectingValue && key != null && currentToken.length() > 0) {
                String value = processValue(currentToken.toString().trim());
                result.put(key, value);
            }
        }

        return result;
    }

    private static String processValue(String valueStr) {
        if (valueStr.startsWith("\"") && valueStr.endsWith("\"")) {
            valueStr = valueStr.substring(1, valueStr.length() - 1);
            return unescapeJson(valueStr);
        }
        return valueStr;
    }

    private static List<CustomField> parseCustomFieldsFromJson(String fieldsJson) {
        List<CustomField> fields = new ArrayList<>();
        if (fieldsJson == null) {
            return fields;
        }
        String trimmed = fieldsJson.trim();
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            return fields;
        }
        String body = trimmed.substring(1, trimmed.length() - 1);
        int braceCount = 0;
        StringBuilder currentItem = new StringBuilder();
        for (char c : body.toCharArray()) {
            if (c == '{') {
                braceCount++;
                currentItem.append(c);
            } else if (c == '}') {
                braceCount--;
                if (braceCount >= 0) {
                    currentItem.append(c);
                }
                if (braceCount == 0 && currentItem.length() > 0) {
                    Map<String, String> values = parseJsonObject(currentItem.toString().trim());
                    String name = values.get("name");
                    String value = values.get("value");
                    boolean sensitive = Boolean.parseBoolean(values.get("sensitive"));
                    if ((name != null && !name.isBlank()) || (value != null && !value.isEmpty())) {
                        fields.add(new CustomField(name, value, sensitive));
                    }
                    currentItem.setLength(0);
                }
            } else if (braceCount > 0) {
                currentItem.append(c);
            }
        }
        return fields;
    }

    private static List<PasswordHistory> parseHistoryFromJson(String historyJson) {
        List<PasswordHistory> history = new ArrayList<>();
        historyJson = historyJson.trim();

        if (historyJson.startsWith("[") && historyJson.endsWith("]")) {
            historyJson = historyJson.substring(1, historyJson.length() - 1);

            int braceCount = 0;
            StringBuilder currentItem = new StringBuilder();

            for (char c : historyJson.toCharArray()) {
                if (c == '{') {
                    braceCount++;
                    currentItem.append(c);
                } else if (c == '}') {
                    braceCount--;
                    if (braceCount >= 0) {
                        currentItem.append(c);
                    }
                    if (braceCount == 0 && currentItem.length() > 0) {
                        Map<String, String> values = parseJsonObject(currentItem.toString().trim());
                        String ts = values.get("timestamp");
                        if (ts == null) {
                            ts = values.get("changedAt");
                        }
                        history.add(new PasswordHistory(ts, values.get("password")));
                        currentItem.setLength(0);
                    }
                } else if (braceCount > 0) {
                    currentItem.append(c);
                }
            }
        }

        return history;
    }

    private String escapeJson(String str) {
        if (str == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : str.toCharArray()) {
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '/': sb.append("\\/"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default: sb.append(c); break;
            }
        }
        return sb.toString();
    }

    private static String unescapeJson(String str) {
        if (str == null) return "";
        StringBuilder result = new StringBuilder();
        boolean escaped = false;
        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            if (escaped) {
                switch (c) {
                    case 'n': result.append('\n'); break;
                    case 'r': result.append('\r'); break;
                    case 't': result.append('\t'); break;
                    case '"': result.append('"'); break;
                    case '\\': result.append('\\'); break;
                    case '/': result.append('/'); break;
                    default: result.append('\\').append(c); break;
                }
                escaped = false;
            } else {
                if (c == '\\') {
                    escaped = true;
                } else {
                    result.append(c);
                }
            }
        }
        if (escaped) {
            result.append('\\');
        }
        return result.toString();
    }

    // Getters and setters
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public EntryType getEntryType() { return entryType; }
    public void setEntryType(EntryType entryType) {
        this.entryType = entryType == null ? EntryType.WEBSITE : entryType;
    }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = normalizeCategory(category); }
    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }
    public String getSite() { return site; }
    public String getUrl() { return url; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getNotes() { return notes; }
    public String getCreatedTime() { return createdTime; }
    public String getModifiedTime() { return modifiedTime; }
    public List<CustomField> getCustomFields() { return customFields; }
    public void setCustomFields(List<CustomField> customFields) {
        this.customFields = copyCustomFields(customFields);
    }
    public List<PasswordHistory> getHistory() { return history; }
    public List<PasswordHistory> getPasswordHistory() { return history; }
    public void setCreatedTime(String createdTime) { this.createdTime = createdTime; }
    public void setModifiedTime(String modifiedTime) { this.modifiedTime = modifiedTime; }
    public void addToHistory(PasswordHistory history) {
        if (history != null) {
            this.history.add(history);
        }
    }
}
