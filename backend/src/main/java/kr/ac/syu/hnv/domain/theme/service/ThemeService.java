package kr.ac.syu.hnv.domain.theme.service;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.news.dto.NewsResponse;
import kr.ac.syu.hnv.domain.news.repository.NewsRepository;
import kr.ac.syu.hnv.domain.theme.dto.AdminThemeDetailResponse;
import kr.ac.syu.hnv.domain.theme.dto.AdminThemeResponse;
import kr.ac.syu.hnv.domain.theme.dto.ThemeDetailResponse;
import kr.ac.syu.hnv.domain.theme.dto.ThemeRequest;
import kr.ac.syu.hnv.domain.theme.dto.ThemeResponse;
import kr.ac.syu.hnv.domain.theme.entity.Theme;
import kr.ac.syu.hnv.domain.theme.repository.ThemeRepository;
import kr.ac.syu.hnv.global.common.ContentFinder;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.common.SearchParams;
import kr.ac.syu.hnv.global.common.Versions;
import kr.ac.syu.hnv.global.common.CatalogueOrder;
import kr.ac.syu.hnv.global.common.OrderRequest;
import kr.ac.syu.hnv.global.common.OrderResponse;
import kr.ac.syu.hnv.global.exception.CustomException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.stream.Stream;

@Service
@Transactional
@RequiredArgsConstructor
public class ThemeService {

    private static final int RELATED_NEWS_LIMIT = 5;

    private final ThemeRepository themeRepository;
    private final NewsRepository newsRepository;
    private final ContentFinder contentFinder;
    private final Clock clock;
    private final CatalogueOrder catalogueOrder;

    @Transactional(readOnly = true)
    public PageResponse<ThemeResponse> searchPublic(String q, int page, int size) {
        return PageResponse.of(search(q).filter(Theme::isPublic).map(ThemeResponse::from).toList(), page, size);
    }

    @Transactional(readOnly = true)
    public ThemeDetailResponse getPublicDetail(String id) {
        Theme theme = contentFinder.find(Theme.class, id);
        if (!theme.isPublic()) {
            throw CustomException.notFound();
        }
        List<NewsResponse> news = newsRepository.findAllPublished().stream()
                .filter(item -> item.getThemes().contains(theme))
                .limit(RELATED_NEWS_LIMIT)
                .map(NewsResponse::from)
                .toList();
        return ThemeDetailResponse.of(theme, news);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminThemeResponse> searchAdmin(Boolean visible, String q, int page, int size) {
        return PageResponse.of(search(q)
                .filter(theme -> visible == null || theme.isVisible() == visible)
                .map(AdminThemeResponse::from)
                .toList(), page, size);
    }

    @Transactional(readOnly = true)
    public AdminThemeDetailResponse getAdminDetail(String id) {
        return AdminThemeDetailResponse.from(contentFinder.find(Theme.class, id));
    }

    public AdminThemeDetailResponse create(ThemeRequest request) {
        catalogueOrder.lock("themes");
        Versions.requireAbsentOnCreate(request.version());
        int last = request.sortOrder() == null ? catalogueOrder.lastPosition(Theme.class, Theme::getSortOrder) : request.sortOrder();
        Media image = contentFinder.reference(Media.class, request.imageId());
        List<Member> members = contentFinder.references(Member.class, request.memberIds());
        Theme theme = Theme.create(request, image, members, clock.instant());
        theme.replaceAttachments(contentFinder.references(Attachment.class, request.attachmentIds()));
        theme.reorder(last);
        return finish(themeRepository.save(theme));
    }

    /** 잠금 순서: 테마 → 이미지 → 연구원. */
    public AdminThemeDetailResponse update(String id, ThemeRequest request) {
        catalogueOrder.lock("themes");
        Theme theme = contentFinder.findForUpdate(Theme.class, id);
        theme.requireVersion(request.version());
        Media image = contentFinder.reference(Media.class, request.imageId());
        List<Member> members = contentFinder.references(Member.class, request.memberIds());
        List<Attachment> attachments = request.attachmentIds() == null ? null : contentFinder.references(Attachment.class, request.attachmentIds());
        theme.update(request, image, members);
        if (attachments != null) theme.replaceAttachments(attachments);
        return finish(theme);
    }

    public void delete(String id, long version) {
        catalogueOrder.lock("themes");
        Theme theme = contentFinder.findForUpdate(Theme.class, id);
        theme.requireVersion(version);
        theme.markDeleted(clock.instant());
    }

    public OrderResponse reorder(OrderRequest request) {
        return catalogueOrder.reorder("themes", Theme.class, request, Theme::reorder);
    }

    private Stream<Theme> search(String q) {
        String keyword = SearchParams.keyword(q);
        return themeRepository.findAllByDeletedAtIsNull().stream()
                .filter(theme -> SearchParams.matches(keyword, theme.getTitle(), theme.getSummary()))
                .sorted(Theme.DISPLAY_ORDER);
    }

    private AdminThemeDetailResponse finish(Theme theme) {
        theme.touch(clock.instant());
        themeRepository.flush();
        return AdminThemeDetailResponse.from(theme);
    }
}
