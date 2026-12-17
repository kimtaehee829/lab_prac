package kr.ac.syu.hnv.domain.media.dto;

import kr.ac.syu.hnv.domain.media.entity.Media;

public record MediaResponse(String id, String url, String altText, String sourceCredit, String contentType,
                            long sizeBytes, int width, int height, long version) {

    /** 연결이 없거나 삭제된 이미지는 null. */
    public static MediaResponse from(Media media) {
        if (media == null || !media.isLive()) {
            return null;
        }
        return new MediaResponse(media.getId().toString(), media.getUrl(), media.getAltText(), media.getSourceCredit(),
                media.getContentType(), media.getSizeBytes(), media.getWidth(), media.getHeight(), media.getVersion());
    }
}
