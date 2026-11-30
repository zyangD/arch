package com.arch.nancheng.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * MD5 工具类
 * <p>用于对用户登录密码做单向散列，避免明文落库。编码结果为 32 位小写十六进制串。</p>
 */
public final class Md5Util {

    private Md5Util() {
    }

    /**
     * 对明文做 MD5 散列，返回 32 位小写十六进制串。
     *
     * @param plain 明文（如登录密码），为 null 时返回 null
     * @return 32 位小写十六进制 MD5 串
     */
    public static String md5(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] bytes = md.digest(plain.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 算法不可用", e);
        }
    }

    /**
     * 判断字符串是否已是 32 位 MD5 十六进制串（用于区分明文与已加密密码）。
     *
     * @param s 待判断字符串
     * @return 形如 {@code [0-9a-f]{32}} 时返回 true
     */
    public static boolean isMd5Hex(String s) {
        if (s == null) {
            return false;
        }
        return s.matches("^[0-9a-fA-F]{32}$");
    }
}
