package kr.ac.syu.hnv.domain.site.service;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.news.dto.NewsResponse;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.news.repository.NewsRepository;
import kr.ac.syu.hnv.domain.site.dto.AdminSiteSettingsResponse;
import kr.ac.syu.hnv.domain.site.dto.HomeResponse;
import kr.ac.syu.hnv.domain.site.dto.SiteResponse;
import kr.ac.syu.hnv.domain.site.dto.SiteSettingsRequest;
import kr.ac.syu.hnv.domain.site.entity.SiteSettings;
import kr.ac.syu.hnv.domain.site.repository.SiteSettingsRepository;
import kr.ac.syu.hnv.domain.theme.dto.ThemeResponse;
import kr.ac.syu.hnv.domain.theme.entity.Theme;
import kr.ac.syu.hnv.domain.theme.repository.ThemeRepository;
import kr.ac.syu.hnv.global.common.ContentFinder;
import kr.ac.syu.hnv.global.common.EntityLocker;
import kr.ac.syu.hnv.global.common.Versions;
import kr.ac.syu.hnv.global.exception.CustomException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Service
@Transactional
@RequiredArgsConstructor
public class SiteService {

    private static final int HOME_ITEM_LIMIT = 3;

    private final SiteSettingsRepository siteSettingsRepository;
    private final ThemeRepository themeRepository;
    private final NewsRepository newsRepository;
    private final ContentFinder contentFinder;
    private final EntityLocker entityLocker;
    private final Clock clock;

    /** 추천 항목을 먼저 넣고 모자라면 공개 콘텐츠로 채운다. 뉴스는 가장 최근 발행 월의 글만 쓴다. */
    @Transactional(readOnly = true)
    public HomeResponse getHome() {
        SiteSettings site = siteSettingsRepository.getCurrent();
        List<News> published = newsRepository.findAllPublished();
        String latestMonth = published.stream().map(News::getIssueMonth).max(Comparator.naturalOrder()).orElse(null);

        List<ThemeResponse> themes = Stream.concat(
                        site.getFeaturedThemes().stream(),
                        themeRepository.findAllByDeletedAtIsNull().stream().sorted(Theme.DISPLAY_ORDER))
                .filter(Theme::isPublic)
                .distinct()
                .limit(HOME_ITEM_LIMIT)
                .map(ThemeResponse::from)
                .toList();
        List<NewsResponse> news = Stream.concat(site.getFeaturedNews().stream(), published.stream())
                .filter(News::isPublic)
                .filter(item -> item.getIssueMonth().equals(latestMonth))
                .distinct()
                .limit(HOME_ITEM_LIMIT)
                .map(NewsResponse::from)
                .toList();
        return new HomeResponse(SiteResponse.from(site), themes, latestMonth, news);
    }

    @Transactional(readOnly = true)
    public AdminSiteSettingsResponse getSettings() {
        return AdminSiteSettingsResponse.from(siteSettingsRepository.getCurrent());
    }

    /** 잠금 순서: 설정 → 추천 테마 → 추천 뉴스 → 대표 이미지. */
    public AdminSiteSettingsResponse updateSettings(SiteSettingsRequest request) {
        SiteSettings site = entityLocker.lock(SiteSettings.class, SiteSettings.SINGLETON_ID);
        Versions.require(site.getVersion(), request.version());
        List<Theme> themes = contentFinder.references(Theme.class, request.featuredThemeIds());
        List<News> news = contentFinder.references(News.class, request.featuredNewsIds());
        requireAll(themes, Theme::isPublic, "featuredThemeIds", "Choose a visible theme.");
        requireAll(news, News::isPublic, "featuredNewsIds", "Choose a published news item.");
        Media heroImage = contentFinder.reference(Media.class, request.heroImageId());
        site.update(request, heroImage, themes, news, clock.instant());
        siteSettingsRepository.flush();
        return AdminSiteSettingsResponse.from(site);
    }

    private static <T> void requireAll(List<T> items, Predicate<T> rule, String field, String message) {
        for (int i = 0; i < items.size(); i++) {
            if (!rule.test(items.get(i))) {
                throw CustomException.invalidField(field + "[" + i + "]", message);
            }
        }
    }
}
