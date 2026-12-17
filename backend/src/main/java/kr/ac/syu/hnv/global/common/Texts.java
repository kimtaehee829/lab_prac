package kr.ac.syu.hnv.global.common;

public final class Texts {

    private Texts() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    public static String orNull(String value) {
        return isBlank(value) ? null : value;
    }
}
