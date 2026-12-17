package kr.ac.syu.hnv.domain.media.dto;

import kr.ac.syu.hnv.domain.media.entity.Media;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record AdminMediaDetailResponse(@JsonUnwrapped MediaResponse media, boolean inUse,
                                       List<MediaUsageResponse> usages) {

    public static AdminMediaDetailResponse of(Media media, List<MediaUsageResponse> usages) {
        return new AdminMediaDetailResponse(MediaResponse.from(media), !usages.isEmpty(), usages);
    }
}
