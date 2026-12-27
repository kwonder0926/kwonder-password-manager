package com.kwonder.model;

/**
 * 密码记录类型，决定表单字段标签、底部快捷按钮文案以及安全体检规则。
 */
public enum EntryType {
    WEBSITE("WEBSITE", "网站账号", "URL", "用户名", "密码", "复制用户名", "复制密码", "复制链接"),
    API_KEY("API_KEY", "API 密钥", "Base URL", "模型名称/账号", "API Key", "复制模型/账号", "复制 API Key", "复制 Base URL"),
    OTHER("OTHER", "其他", "地址/链接", "账号/标识", "密钥/密码", "复制账号", "复制密码", "复制链接");

    private final String persistedValue;
    private final String displayName;
    private final String urlLabel;
    private final String usernameLabel;
    private final String passwordLabel;
    private final String copyUsernameLabel;
    private final String copyPasswordLabel;
    private final String copyUrlLabel;

    EntryType(String persistedValue, String displayName,
              String urlLabel, String usernameLabel, String passwordLabel,
              String copyUsernameLabel, String copyPasswordLabel, String copyUrlLabel) {
        this.persistedValue = persistedValue;
        this.displayName = displayName;
        this.urlLabel = urlLabel;
        this.usernameLabel = usernameLabel;
        this.passwordLabel = passwordLabel;
        this.copyUsernameLabel = copyUsernameLabel;
        this.copyPasswordLabel = copyPasswordLabel;
        this.copyUrlLabel = copyUrlLabel;
    }

    public String getPersistedValue() {
        return persistedValue;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getUrlLabel() {
        return urlLabel;
    }

    public String getUsernameLabel() {
        return usernameLabel;
    }

    public String getPasswordLabel() {
        return passwordLabel;
    }

    public String getCopyUsernameLabel() {
        return copyUsernameLabel;
    }

    public String getCopyPasswordLabel() {
        return copyPasswordLabel;
    }

    public String getCopyUrlLabel() {
        return copyUrlLabel;
    }

    public static EntryType fromPersisted(String value) {
        if (value != null) {
            String normalized = value.trim();
            for (EntryType type : values()) {
                if (type.persistedValue.equalsIgnoreCase(normalized)
                        || type.name().equalsIgnoreCase(normalized)) {
                    return type;
                }
            }
        }
        return WEBSITE;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
