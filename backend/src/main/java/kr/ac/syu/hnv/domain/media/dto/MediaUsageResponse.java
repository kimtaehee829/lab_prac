package kr.ac.syu.hnv.domain.media.dto;

import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.news.entity.NewsStatus;
import kr.ac.syu.hnv.domain.site.entity.SiteSettings;
import kr.ac.syu.hnv.domain.theme.entity.Theme;

import com.fasterxml.jackson.annotation.JsonInclude;

/** 이미지를 쓰는 콘텐츠. 뉴스는 status, 연구원·테마는 isVisible을 함께 보낸다. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MediaUsageResponse(String type, String id, String title, NewsStatus status, Boolean isVisible) {

    public static MediaUsageResponse from(SiteSettings site) {
        return new MediaUsageResponse("site-settings", site.getId().toString(), site.getLabName(), null, null);
    }

    public static MediaUsageResponse from(News news) {
        return new MediaUsageResponse("news", news.getId().toString(), news.getTitle(), news.getStatus(), null);
    }

    public static MediaUsageResponse from(Member member) {
        return new MediaUsageResponse("members", member.getId().toString(), member.getNameEn(), null, member.isVisible());
    }

    public static MediaUsageResponse from(Theme theme) {
        return new MediaUsageResponse("themes", theme.getId().toString(), theme.getTitle(), null, theme.isVisible());
    }
}
