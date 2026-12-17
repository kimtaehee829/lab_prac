package kr.ac.syu.hnv.domain.site.dto;

import kr.ac.syu.hnv.domain.news.dto.AdminNewsResponse;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.site.entity.SiteSettings;
import kr.ac.syu.hnv.domain.theme.dto.AdminThemeResponse;
import kr.ac.syu.hnv.domain.theme.entity.Theme;
import kr.ac.syu.hnv.global.common.LiveIds;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record AdminSiteSettingsResponse(@JsonUnwrapped SiteResponse site, String heroImageId,
                                        List<String> featuredThemeIds, List<String> featuredNewsIds,
                                        List<AdminThemeResponse> themes, List<AdminNewsResponse> news) {

    public static AdminSiteSettingsResponse from(SiteSettings settings) {
        SiteResponse site = SiteResponse.from(settings);
        return new AdminSiteSettingsResponse(site, site.heroImage() == null ? null : site.heroImage().id(),
                LiveIds.of(settings.getFeaturedThemes()), LiveIds.of(settings.getFeaturedNews()),
                settings.getFeaturedThemes().stream().filter(Theme::isLive).map(AdminThemeResponse::from).toList(),
                settings.getFeaturedNews().stream().filter(News::isLive).map(AdminNewsResponse::from).toList());
    }
}
