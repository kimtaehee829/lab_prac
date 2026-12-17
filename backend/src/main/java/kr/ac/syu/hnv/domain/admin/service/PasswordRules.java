package kr.ac.syu.hnv.domain.admin.service;

import java.nio.charset.StandardCharsets;

public final class PasswordRules {

    static final String INITIAL_PASSWORD = "0000";

    private static final int BCRYPT_MAX_BYTES = 72;

    private PasswordRules() {
    }

    /** BCrypt는 72바이트까지만 비교하므로 더 긴 값은 일치로 보지 않는다. */
    public static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES;
    }

    static boolean isAllowed(String password) {
        int length = password.codePointCount(0, password.length());
        return !password.isBlank() && length >= 8 && length <= 64
                && fitsBcrypt(password) && !password.equals(INITIAL_PASSWORD);
    }
}
