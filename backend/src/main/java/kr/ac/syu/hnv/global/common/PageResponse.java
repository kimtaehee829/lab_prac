package kr.ac.syu.hnv.global.common;

import kr.ac.syu.hnv.global.exception.CustomException;

import java.util.List;

public record PageResponse<T>(List<T> items, int page, int size, int totalElements, int totalPages) {

    public static <T> PageResponse<T> of(List<T> all, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw CustomException.invalid("page must be nonnegative and size between 1 and 50.");
        }
        int from = (int) Math.min((long) page * size, all.size());
        int to = Math.min(from + size, all.size());
        return new PageResponse<>(all.subList(from, to), page, size, all.size(), (all.size() + size - 1) / size);
    }
}
