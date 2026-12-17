package kr.ac.syu.hnv.domain.media.dto;

import kr.ac.syu.hnv.domain.media.entity.Media;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record AdminMediaResponse(@JsonUnwrapped MediaResponse media, boolean inUse) {

    public static AdminMediaResponse of(Media media, boolean inUse) {
        return new AdminMediaResponse(MediaResponse.from(media), inUse);
    }
}
