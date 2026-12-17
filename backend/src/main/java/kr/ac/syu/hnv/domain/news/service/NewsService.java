package kr.ac.syu.hnv.domain.news.service;

import kr.ac.syu.hnv.domain.admin.service.AdminAccountService;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.news.dto.AdminNewsDetailResponse;
import kr.ac.syu.hnv.domain.news.dto.AdminNewsResponse;
import kr.ac.syu.hnv.domain.news.dto.NewsArchiveResponse;
import kr.ac.syu.hnv.domain.news.dto.NewsDetailResponse;
import kr.ac.syu.hnv.domain.news.dto.NewsRequest;
import kr.ac.syu.hnv.domain.news.dto.NewsResponse;
import kr.ac.syu.hnv.domain.news.dto.NewsSearchCondition;
import kr.ac.syu.hnv.domain.news.dto.NewsStatusRequest;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.news.entity.NewsReferences;
import kr.ac.syu.hnv.domain.news.repository.NewsRepository;
import kr.ac.syu.hnv.domain.theme.entity.Theme;
import kr.ac.syu.hnv.global.common.ContentFinder;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.common.SearchParams;
import kr.ac.syu.hnv.global.common.Texts;
import kr.ac.syu.hnv.global.common.Versions;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.security.AdminPrincipal;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

@Service
@Transactional
@RequiredArgsConstructor
public class NewsService {

    private final NewsRepository newsRepository;
    private final AdminAccountService adminAccountService;
    private final ContentFinder contentFinder;
    private final IssueMonthValidator issueMonthValidator;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<NewsResponse> searchPublic(NewsSearchCondition condition, int page, int size) {
        validate(condition);
        return PageResponse.of(filter(newsRepository.findAllPublished(), condition).map(NewsResponse::from).toList(),
                page, size);
    }

    @Transactional(readOnly = true)
    public NewsDetailResponse getPublicDetail(String id) {
        News news = contentFinder.find(News.class, id);
        if (!news.isPublic()) {
            throw CustomException.notFound();
        }
        return NewsDetailResponse.from(news);
    }

    /** 공개 글이 있는 월과 글 개수, 최신 월부터. */
    @Transactional(readOnly = true)
    public List<NewsArchiveResponse> getArchive() {
        Map<String, Long> counts = new TreeMap<>(Comparator.reverseOrder());
        newsRepository.findAllPublished().forEach(news -> counts.merge(news.getIssueMonth(), 1L, Long::sum));
        return counts.entrySet().stream()
                .map(entry -> new NewsArchiveResponse(entry.getKey(), entry.getValue()))
                .toList();
    }

    /** 상태를 지정하지 않으면 임시·공개·숨김 글을 모두 보여준다. 삭제한 글은 나오지 않는다. */
    @Transactional(readOnly = true)
    public PageResponse<AdminNewsResponse> searchAdmin(NewsSearchCondition condition, int page, int size) {
        validate(condition);
        return PageResponse.of(filter(newsRepository.findAllByDeletedAtIsNull(), condition)
                .filter(news -> condition.status() == null || news.getStatus() == condition.status())
                .sorted(News.LATEST_FIRST)
                .map(AdminNewsResponse::from)
                .toList(), page, size);
    }

    @Transactional(readOnly = true)
    public AdminNewsDetailResponse getAdminDetail(String id) {
        return AdminNewsDetailResponse.from(contentFinder.find(News.class, id));
    }

    public AdminNewsDetailResponse create(NewsRequest request, AdminPrincipal principal) {
        Versions.requireAbsentOnCreate(request.version());
        issueMonthValidator.validate(request.issueMonth());
        NewsReferences references = findReferences(request);
        List<Attachment> attachments = contentFinder.references(Attachment.class, request.attachmentIds());
        News news = News.create(request, references, adminAccountService.requireCurrent(principal), clock.instant());
        news.replaceAttachments(attachments);
        return finish(newsRepository.save(news));
    }

    public AdminNewsDetailResponse update(String id, NewsRequest request, AdminPrincipal principal) {
        News news = contentFinder.findForUpdate(News.class, id);
        news.requireVersion(request.version());
        issueMonthValidator.validate(request.issueMonth());
        NewsReferences references = findReferences(request);
        List<Attachment> attachments = request.attachmentIds() == null ? null : contentFinder.references(Attachment.class, request.attachmentIds());
        news.update(request, references, adminAccountService.requireCurrent(principal));
        if (attachments != null) news.replaceAttachments(attachments);
        return finish(news);
    }

    public AdminNewsDetailResponse changeStatus(String id, NewsStatusRequest request, AdminPrincipal principal) {
        News news = contentFinder.findForUpdate(News.class, id);
        news.requireVersion(request.version());
        news.changeStatus(request.status(), adminAccountService.requireCurrent(principal), clock.instant());
        return finish(news);
    }

    public void delete(String id, long version) {
        News news = contentFinder.findForUpdate(News.class, id);
        news.requireVersion(version);
        news.markDeleted(clock.instant());
    }

    /** 잠금 순서: 뉴스 → 대표 이미지 → 본문 이미지 → 연구원 → 테마. */
    private NewsReferences findReferences(NewsRequest request) {
        Media coverImage = contentFinder.reference(Media.class, request.coverImageId());
        List<Media> bodyImages = contentFinder.references(Media.class, request.bodyImageIds());
        List<Member> members = contentFinder.references(Member.class, request.memberIds());
        List<Theme> themes = contentFinder.references(Theme.class, request.themeIds());
        return new NewsReferences(coverImage, bodyImages, members, themes);
    }

    private void validate(NewsSearchCondition condition) {
        SearchParams.keyword(condition.keyword());
        boolean hasMonth = !Texts.isBlank(condition.month());
        boolean hasYear = !Texts.isBlank(condition.year());
        if (hasMonth && hasYear) {
            throw CustomException.invalid("month and year cannot be combined.");
        }
        if (hasMonth) {
            issueMonthValidator.validate(condition.month());
        }
        if (hasYear && !condition.year().matches("[0-9]{4}")) {
            throw CustomException.invalid("Invalid year.");
        }
    }

    private static Stream<News> filter(List<News> news, NewsSearchCondition condition) {
        return news.stream()
                .filter(item -> condition.category() == null || item.getCategory() == condition.category())
                .filter(item -> Texts.isBlank(condition.month()) || item.getIssueMonth().equals(condition.month()))
                .filter(item -> Texts.isBlank(condition.year()) || item.getIssueMonth().startsWith(condition.year() + "-"))
                .filter(item -> SearchParams.matches(condition.keyword(), item.getTitle(), item.getSummary()));
    }

    private AdminNewsDetailResponse finish(News news) {
        news.touch(clock.instant());
        newsRepository.flush();
        return AdminNewsDetailResponse.from(news);
    }
}
