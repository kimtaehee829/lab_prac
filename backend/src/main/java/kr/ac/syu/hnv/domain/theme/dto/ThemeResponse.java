package kr.ac.syu.hnv.domain.theme.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.theme.entity.Theme;

/** 방문자용 테마 카드. */
public record ThemeResponse(String id, String title, String summary, String descriptionMarkdown, String descriptionHtml, MediaResponse image,
                            long version) {

    public static ThemeResponse from(Theme theme) {
        return new ThemeResponse(theme.getId().toString(), theme.getTitle(), theme.getSummary(),
                theme.getDescriptionMarkdown(), theme.getDescriptionHtml(), MediaResponse.from(theme.getImage()), theme.getVersion());
    }
}
