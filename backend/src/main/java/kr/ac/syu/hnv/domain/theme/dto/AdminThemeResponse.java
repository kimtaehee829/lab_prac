package kr.ac.syu.hnv.domain.theme.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.theme.entity.Theme;
import kr.ac.syu.hnv.global.common.LiveIds;

import java.time.Instant;
import java.util.List;

public record AdminThemeResponse(String id, String title, String summary, String descriptionMarkdown, String descriptionHtml,
                                 MediaResponse image, String imageId, List<String> memberIds, int sortOrder,
                                 boolean isVisible, Instant updatedAt, long version) {

    public static AdminThemeResponse from(Theme theme) {
        MediaResponse image = MediaResponse.from(theme.getImage());
        return new AdminThemeResponse(theme.getId().toString(), theme.getTitle(), theme.getSummary(),
                theme.getDescriptionMarkdown(), theme.getDescriptionHtml(), image, image == null ? null : image.id(),
                LiveIds.of(theme.getMembers()), theme.getSortOrder(), theme.isVisible(), theme.getUpdatedAt(),
                theme.getVersion());
    }
}
