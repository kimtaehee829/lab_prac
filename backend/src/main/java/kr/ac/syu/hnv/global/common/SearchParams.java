package kr.ac.syu.hnv.global.common;

import kr.ac.syu.hnv.global.exception.CustomException;

import java.util.Locale;

/** 목록 API의 선택 필터 해석. 빈 값은 필터 없음으로 본다. */
public final class SearchParams {

    private SearchParams() {
    }

    public static <E extends Enum<E>> E enumValue(String name, String raw, Class<E> type) {
        if (Texts.isBlank(raw)) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw);
        } catch (IllegalArgumentException e) {
            throw CustomException.invalid("Invalid " + name + " filter.");
        }
    }

    public static Boolean booleanValue(String name, String raw) {
        if (Texts.isBlank(raw)) {
            return null;
        }
        if (!raw.equals("true") && !raw.equals("false")) {
            throw CustomException.invalid("Invalid " + name + " filter.");
        }
        return Boolean.valueOf(raw);
    }

    public static String keyword(String raw) {
        if (raw != null && raw.length() > 100) {
            throw CustomException.invalid("q must be at most 100 characters.");
        }
        return raw;
    }

    public static boolean matches(String keyword, String first, String second) {
        if (Texts.isBlank(keyword)) {
            return true;
        }
        String target = Texts.orEmpty(first) + " " + Texts.orEmpty(second);
        return target.toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT));
    }
}
