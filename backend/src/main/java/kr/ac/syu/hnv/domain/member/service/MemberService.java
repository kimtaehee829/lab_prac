package kr.ac.syu.hnv.domain.member.service;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.dto.AdminMemberResponse;
import kr.ac.syu.hnv.domain.member.dto.MemberDetailResponse;
import kr.ac.syu.hnv.domain.member.dto.MemberRequest;
import kr.ac.syu.hnv.domain.member.dto.MemberResponse;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.member.entity.MemberRole;
import kr.ac.syu.hnv.domain.member.entity.MembershipStatus;
import kr.ac.syu.hnv.domain.member.repository.MemberRepository;
import kr.ac.syu.hnv.domain.news.dto.NewsResponse;
import kr.ac.syu.hnv.domain.news.repository.NewsRepository;
import kr.ac.syu.hnv.domain.theme.dto.ThemeResponse;
import kr.ac.syu.hnv.domain.theme.repository.ThemeRepository;
import kr.ac.syu.hnv.global.common.ContentFinder;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.common.SearchParams;
import kr.ac.syu.hnv.global.common.Texts;
import kr.ac.syu.hnv.global.common.Versions;
import kr.ac.syu.hnv.global.common.CatalogueOrder;
import kr.ac.syu.hnv.global.common.OrderRequest;
import kr.ac.syu.hnv.global.common.OrderResponse;
import kr.ac.syu.hnv.global.exception.CustomException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

@Service
@Transactional
@RequiredArgsConstructor
public class MemberService {

    private static final int RELATED_NEWS_LIMIT = 5;

    private final MemberRepository memberRepository;
    private final ThemeRepository themeRepository;
    private final NewsRepository newsRepository;
    private final ContentFinder contentFinder;
    private final Clock clock;
    private final CatalogueOrder catalogueOrder;

    /** 상태를 지정하지 않으면 현재 구성원만 보여준다. */
    @Transactional(readOnly = true)
    public PageResponse<MemberResponse> searchPublic(MembershipStatus status, MemberRole role, String q, int page, int size) {
        MembershipStatus selected = status == null ? MembershipStatus.CURRENT : status;
        return PageResponse.of(search(selected, role, q).filter(Member::isPublic).map(MemberResponse::from).toList(),
                page, size);
    }

    @Transactional(readOnly = true)
    public MemberDetailResponse getPublicDetail(String id) {
        Member member = contentFinder.find(Member.class, id);
        if (!member.isPublic()) {
            throw CustomException.notFound();
        }
        List<ThemeResponse> themes = themeRepository.findAllByDeletedAtIsNull().stream()
                .filter(theme -> theme.isPublic() && theme.getMembers().contains(member))
                .map(ThemeResponse::from)
                .toList();
        List<NewsResponse> news = newsRepository.findAllPublished().stream()
                .filter(item -> item.getMembers().contains(member))
                .limit(RELATED_NEWS_LIMIT)
                .map(NewsResponse::from)
                .toList();
        return new MemberDetailResponse(MemberResponse.from(member), themes, news);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminMemberResponse> searchAdmin(MembershipStatus status, MemberRole role, Boolean visible,
                                                         String q, int page, int size) {
        return PageResponse.of(search(status, role, q)
                .filter(member -> visible == null || member.isVisible() == visible)
                .map(AdminMemberResponse::from)
                .toList(), page, size);
    }

    @Transactional(readOnly = true)
    public AdminMemberResponse getAdminDetail(String id) {
        return AdminMemberResponse.from(contentFinder.find(Member.class, id));
    }

    public AdminMemberResponse create(MemberRequest request) {
        catalogueOrder.lock("members");
        Versions.requireAbsentOnCreate(request.version());
        validate(request);
        Instant now = clock.instant();
        int last = request.sortOrder() == null ? catalogueOrder.lastPosition(Member.class, Member::getSortOrder) : request.sortOrder();
        Member member = Member.create(request, contentFinder.reference(Media.class, request.photoId()), now);
        member.reorder(last);
        return finish(memberRepository.save(member));
    }

    public AdminMemberResponse update(String id, MemberRequest request) {
        catalogueOrder.lock("members");
        Member member = contentFinder.findForUpdate(Member.class, id);
        member.requireVersion(request.version());
        validate(request);
        member.update(request, contentFinder.reference(Media.class, request.photoId()));
        return finish(member);
    }

    public void delete(String id, long version) {
        catalogueOrder.lock("members");
        Member member = contentFinder.findForUpdate(Member.class, id);
        member.requireVersion(version);
        member.markDeleted(clock.instant());
    }

    public OrderResponse reorder(OrderRequest request) {
        return catalogueOrder.reorder("members", Member.class, request, Member::reorder, MemberService::requireGroupSequence);
    }

    private static void requireGroupSequence(List<Member> ordered) {
        int previous = -1;
        for (Member member : ordered) {
            int group = member.getRole().ordinal() * 2 + (member.getMembershipStatus() == MembershipStatus.CURRENT ? 0 : 1);
            if (group < previous) {
                throw CustomException.invalid("Reorder members only within the same role and membership group. "
                        + "Keep roles PROFESSOR, POSTDOC, PHD, MS, INTEGRATED, UNDERGRADUATE, with CURRENT before ALUMNI in each role.");
            }
            previous = group;
        }
    }

    private Stream<Member> search(MembershipStatus status, MemberRole role, String q) {
        String keyword = SearchParams.keyword(q);
        return memberRepository.findAllByDeletedAtIsNull().stream()
                .filter(member -> role == null || member.getRole() == role)
                .filter(member -> status == null || member.getMembershipStatus() == status)
                .filter(member -> SearchParams.matches(keyword, member.getNameKo(), member.getNameEn()))
                .sorted(Member.DISPLAY_ORDER);
    }

    private static void validate(MemberRequest request) {
        if (request.isVisible() && Texts.isBlank(request.nameEn())) {
            throw CustomException.invalid("A visible member requires nameEn.");
        }
        ProfileUrlValidator.requireWebsite(request.websiteUrl());
        ProfileUrlValidator.requireLinkedin(request.linkedinUrl());
        ProfileUrlValidator.requireScholar(request.googleScholarUrl());
    }

    private AdminMemberResponse finish(Member member) {
        member.touch(clock.instant());
        memberRepository.flush();
        return AdminMemberResponse.from(member);
    }
}
