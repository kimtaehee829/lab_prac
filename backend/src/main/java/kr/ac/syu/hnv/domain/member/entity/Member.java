package kr.ac.syu.hnv.domain.member.entity;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.dto.MemberRequest;
import kr.ac.syu.hnv.global.common.BaseEntity;
import kr.ac.syu.hnv.global.common.Texts;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Entity
@Getter
@Table(name = "member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    /** 표시 순서, ID 순. 조직도는 별도로 역할별로 묶는다. */
    public static final Comparator<Member> DISPLAY_ORDER = Comparator.comparingInt(Member::getSortOrder)
            .thenComparing(Member::getId);

    @Column(nullable = false, length = 100)
    private String nameKo;

    @Column(length = 100)
    private String nameEn = "";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MemberRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MembershipStatus membershipStatus;

    @Column(nullable = false, length = 5000)
    private String bio = "";

    @ElementCollection
    @CollectionTable(name = "member_keyword", joinColumns = @JoinColumn(name = "member_id"))
    @Column(name = "keyword", length = 50)
    @OrderColumn(name = "position")
    private List<String> researchKeywords = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "photo_id")
    private Media photo;

    @Column(length = 254)
    private String email;

    private boolean showEmail;

    @Column(length = 2048)
    private String websiteUrl;

    @Column(length = 2048)
    private String linkedinUrl;

    @Column(length = 2048)
    private String googleScholarUrl;

    private int sortOrder;

    private boolean isVisible;

    public static Member create(MemberRequest request, Media photo, Instant now) {
        Member member = new Member();
        member.initializeTimestamps(now);
        member.apply(request, photo);
        return member;
    }

    public void update(MemberRequest request, Media photo) {
        apply(request, photo);
    }

    /** 방문자에게 보여도 되는지. */
    public boolean isPublic() {
        return isLive() && isVisible;
    }

    /** 공개로 설정한 이메일만 반환한다. */
    public String getPublicEmail() {
        return showEmail ? Texts.orNull(email) : null;
    }

    private void apply(MemberRequest request, Media photo) {
        nameKo = request.nameKo();
        nameEn = Texts.orEmpty(request.nameEn());
        role = request.role();
        membershipStatus = request.membershipStatus();
        bio = Texts.orEmpty(request.bio());
        this.photo = photo;
        email = Texts.orNull(request.email());
        showEmail = request.showEmail();
        websiteUrl = Texts.orNull(request.websiteUrl());
        linkedinUrl = Texts.orNull(request.linkedinUrl());
        googleScholarUrl = Texts.orNull(request.googleScholarUrl());
        researchKeywords.clear();
        if (request.researchKeywords() != null) {
            researchKeywords.addAll(request.researchKeywords());
        }
        if (request.sortOrder() != null) sortOrder = request.sortOrder();
        isVisible = request.isVisible();
    }

    public void reorder(int position) {
        sortOrder = position;
    }
}
