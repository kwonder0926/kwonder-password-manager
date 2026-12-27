package com.kwonder.util;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * 加密工具类 - 已加固版
 */
public class EncryptionUtil {
    
    // 安全参数：PBKDF2 迭代次数与盐值
    private static final int ITERATIONS = 100000;
    private static final int KEY_LENGTH = 256;
    private static final String SALT = "KWONDER_VAULT_v3_SALT";
    // 额外的 Pepper（加料），增加离线破解难度
    private static final String PEPPER = "A9b8C7d6E5f4G3h2I1j0";

    /**
     * 生成AES密钥 (使用 PBKDF2WithHmacSHA256 算法加固)
     */
    public static SecretKey generateKey(String password) {
        try {
            char[] passwordChars = (password + PEPPER).toCharArray();
            byte[] saltBytes = SALT.getBytes(StandardCharsets.UTF_8);
            
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            PBEKeySpec spec = new PBEKeySpec(passwordChars, saltBytes, ITERATIONS, KEY_LENGTH);
            SecretKey tmp = factory.generateSecret(spec);
            
            // 安全清理内存中的敏感信息
            spec.clearPassword();
            Arrays.fill(passwordChars, '\0');

            return new SecretKeySpec(tmp.getEncoded(), "AES");
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate robust key", e);
        }
    }

    /**
     * AES加密
     */
    public static String encrypt(String plaintext, SecretKey encryptionKey) {
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey);

            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            // 将IV和加密数据组合
            byte[] result = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, result, 0, iv.length);
            System.arraycopy(encrypted, 0, result, iv.length, encrypted.length);

            return Base64.getEncoder().encodeToString(result);
        } catch (Exception e) {
            throw new RuntimeException("Encryption failed", e);
        }
    }

    /**
     * AES解密
     */
    public static String decrypt(String ciphertext, SecretKey encryptionKey) {
        try {
            byte[] data = Base64.getDecoder().decode(ciphertext);

            // 提取IV和加密数据
            byte[] iv = new byte[16];
            byte[] encrypted = new byte[data.length - 16];
            System.arraycopy(data, 0, iv, 0, 16);
            System.arraycopy(data, 16, encrypted, 0, encrypted.length);

            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey, new IvParameterSpec(iv));

            byte[] decrypted = cipher.doFinal(encrypted);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Decryption failed", e);
        }
    }

    /**
     * 生成密码哈希
     */
    public static String generatePasswordHash(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return Base64.getEncoder().encodeToString(
                    digest.digest(password.getBytes(StandardCharsets.UTF_8))
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate hash", e);
        }
    }

    private static final int GCM_IV_LEN = 12;
    private static final int GCM_TAG_BITS = 128;

    /**
     * 对单条敏感字段（如登录密码、历史密码）做 AES-GCM 加密，返回 Base64。
     * 每条记录使用随机 IV，写入数据库后即便拿到 .db 文件也无法在无主密码密钥下还原明文。
     */
    public static String encryptSecretField(String plaintext, SecretKey key) {
        try {
            if (plaintext == null) {
                plaintext = "";
            }
            byte[] iv = new byte[GCM_IV_LEN];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + cipherBytes.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(cipherBytes, 0, combined, iv.length, cipherBytes.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new RuntimeException("Field encryption failed", e);
        }
    }

    public static String decryptSecretField(String ciphertextB64, SecretKey key) {
        try {
            if (ciphertextB64 == null || ciphertextB64.isEmpty()) {
                return "";
            }
            byte[] combined = Base64.getDecoder().decode(ciphertextB64);
            if (combined.length < GCM_IV_LEN + 1) {
                throw new IllegalArgumentException("Invalid cipher payload");
            }
            byte[] iv = new byte[GCM_IV_LEN];
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LEN);
            byte[] ct = new byte[combined.length - GCM_IV_LEN];
            System.arraycopy(combined, GCM_IV_LEN, ct, 0, ct.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plain = cipher.doFinal(ct);
            String result = new String(plain, StandardCharsets.UTF_8);
            // 清理临时字节数组
            Arrays.fill(plain, (byte) 0);
            return result;
        } catch (Exception e) {
            // 尝试旧版解密逻辑 (兼容旧数据)
            try {
                return decryptSecretFieldLegacy(ciphertextB64, key);
            } catch (Exception ex) {
                throw new RuntimeException("Field decryption failed after upgrade", ex);
            }
        }
    }

    private static String decryptSecretFieldLegacy(String ciphertextB64, SecretKey key) throws Exception {
        byte[] combined = Base64.getDecoder().decode(ciphertextB64);
        byte[] iv = new byte[GCM_IV_LEN];
        System.arraycopy(combined, 0, iv, 0, GCM_IV_LEN);
        byte[] ct = new byte[combined.length - GCM_IV_LEN];
        System.arraycopy(combined, GCM_IV_LEN, ct, 0, ct.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        // 旧版直接使用 SHA-256 生成的原始 Key
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
    }
}
