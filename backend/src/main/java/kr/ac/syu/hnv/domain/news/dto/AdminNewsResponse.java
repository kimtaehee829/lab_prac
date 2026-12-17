package kr.ac.syu.hnv.domain.news.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.news.entity.NewsCategory;
import kr.ac.syu.hnv.domain.news.entity.NewsStatus;
import kr.ac.syu.hnv.global.common.LiveIds;

import java.time.Instant;
import java.util.List;

public record AdminNewsResponse(String id, String title, String summary, String issueMonth, NewsCategory category,
                                String bodyMarkdown, String bodyHtml, NewsStatus status, MediaResponse coverImage, String coverImageId,
                                List<String> bodyImageIds, List<String> memberIds, List<String> themeIds,
                                Instant publishedAt, Instant updatedAt, long version) {

    public static AdminNewsResponse from(News news) {
        MediaResponse explicitCover = MediaResponse.from(news.getCoverImage());
        MediaResponse coverImage = MediaResponse.from(news.getEffectiveCoverImage());
        return new AdminNewsResponse(news.getId().toString(), news.getTitle(), news.getSummary(), news.getIssueMonth(),
                news.getCategory(), news.getBodyMarkdown(), news.getRenderedBodyHtml(), news.getStatus(), coverImage,
                explicitCover == null ? null : explicitCover.id(), LiveIds.of(news.getBodyImages()),
                LiveIds.of(news.getMembers()), LiveIds.of(news.getThemes()), news.getPublishedAt(),
                news.getUpdatedAt(), news.getVersion());
    }
}
