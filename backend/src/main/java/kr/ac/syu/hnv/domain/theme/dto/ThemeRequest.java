package kr.ac.syu.hnv.domain.theme.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ThemeRequest(
        @NotBlank @Size(max = 100) String title,
        @Size(max = 300) String summary,
        @Size(max = 20000) String descriptionMarkdown,
        @Size(max = 80000) String descriptionHtml,
        String imageId,
        List<String> memberIds,
        @Min(0) @Max(9999) Integer sortOrder,
        boolean isVisible,
        List<@NotBlank String> attachmentIds,
        @PositiveOrZero Long version) {
}
