package kr.ac.syu.hnv.domain.news.dto;

import kr.ac.syu.hnv.domain.news.entity.NewsCategory;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public record NewsRequest(
        @NotBlank @Size(max = 150) String title,
        @Size(max = 300) String summary,
        @NotBlank String issueMonth,
        @NotNull NewsCategory category,
        @Size(max = 50000) String bodyMarkdown,
        @Size(max = 200000) String bodyHtml,
        String coverImageId,
        @Size(max = 20) List<String> bodyImageIds,
        List<String> memberIds,
        @Size(max = 20) List<String> themeIds,
        List<@NotBlank String> attachmentIds,
        @PositiveOrZero Long version) {
}
