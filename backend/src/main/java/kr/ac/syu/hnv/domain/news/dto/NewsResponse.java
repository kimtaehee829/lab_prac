package kr.ac.syu.hnv.domain.news.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.news.entity.NewsCategory;

import java.time.Instant;

/** 방문자용 뉴스 카드. */
public record NewsResponse(String id, String title, String summary, String issueMonth, NewsCategory category,
                           String bodyMarkdown, String bodyHtml, MediaResponse coverImage, Instant publishedAt, long version) {

    public static NewsResponse from(News news) {
        return new NewsResponse(news.getId().toString(), news.getTitle(), news.getSummary(), news.getIssueMonth(),
                news.getCategory(), news.getBodyMarkdown(), news.getRenderedBodyHtml(), MediaResponse.from(news.getEffectiveCoverImage()),
                news.getPublishedAt(), news.getVersion());
    }
}
