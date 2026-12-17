package kr.ac.syu.hnv.global.common;

import java.util.List;

public record OrderResponse(List<Item> items) {
    public record Item(String id, long version, int sortOrder) { }
}
