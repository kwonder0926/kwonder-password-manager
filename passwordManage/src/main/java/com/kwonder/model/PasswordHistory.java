package com.kwonder.model;

/**
 * 密码历史记录类
 */
public class PasswordHistory {
    private String timestamp;
    private String password;

    public PasswordHistory(String timestamp, String password) {
        this.timestamp = timestamp;
        this.password = password;
    }

    public String getTimestamp() { return timestamp; }
    public String getChangedAt() { return timestamp; }
    public String getPassword() { return password; }
}
