package com.kwonder.util;

import java.security.SecureRandom;

/**
 * 密码生成工具类
 */
public class PasswordGeneratorUtil {
    
    /**
     * 生成随机密码
     */
    public static String generatePassword(int length, boolean uppercase, boolean lowercase, 
                                         boolean numbers, boolean symbols) {
        if (length <= 0) {
            return "";
        }

        StringBuilder chars = new StringBuilder();
        if (uppercase) chars.append("ABCDEFGHIJKLMNOPQRSTUVWXYZ");
        if (lowercase) chars.append("abcdefghijklmnopqrstuvwxyz");
        if (numbers) chars.append("0123456789");
        if (symbols) chars.append("!@#$%^&*()-_=+[]{}|;:,.<>?");

        if (chars.length() == 0) {
            chars.append("abcdefghijklmnopqrstuvwxyz");
        }

        SecureRandom random = new SecureRandom();
        StringBuilder password = new StringBuilder();

        for (int i = 0; i < length; i++) {
            password.append(chars.charAt(random.nextInt(chars.length())));
        }

        return password.toString();
    }

    /**
     * 生成默认密码（16位，包含所有字符类型）
     */
    public static String generateDefaultPassword() {
        return generatePassword(16, true, true, true, true);
    }

    /**
     * 评估密码强度
     */
    public static String evaluatePasswordStrength(String password) {
        if (password == null || password.isEmpty()) return "未输入";
        if (password.length() < 6) return "弱";

        int score = 0;
        if (password.length() >= 8) score++;
        if (password.length() >= 12) score++;
        if (password.matches(".*[a-z].*")) score++;
        if (password.matches(".*[A-Z].*")) score++;
        if (password.matches(".*[0-9].*")) score++;
        if (password.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\",./<>?].*")) score++;

        if (score <= 2) return "弱";
        else if (score <= 4) return "中";
        else return "强";
    }
}
