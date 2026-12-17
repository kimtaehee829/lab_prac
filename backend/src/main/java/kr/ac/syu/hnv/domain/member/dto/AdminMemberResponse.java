package kr.ac.syu.hnv.domain.member.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.member.entity.MemberRole;
import kr.ac.syu.hnv.domain.member.entity.MembershipStatus;

import java.time.Instant;
import java.util.List;

/** 관리자용 응답. 비공개 이메일을 포함하므로 공개 API에서 쓰지 않는다. */
public record AdminMemberResponse(String id, String nameKo, String nameEn, MemberRole role,
                                  MembershipStatus membershipStatus, String bio, List<String> researchKeywords,
                                  MediaResponse photo, String photoId, MemberLinksResponse links, String email,
                                  boolean showEmail, String websiteUrl, String linkedinUrl, String googleScholarUrl,
                                  int sortOrder, boolean isVisible, Instant updatedAt, long version) {

    public static AdminMemberResponse from(Member member) {
        MediaResponse photo = MediaResponse.from(member.getPhoto());
        return new AdminMemberResponse(member.getId().toString(), member.getNameKo(), member.getNameEn(),
                member.getRole(), member.getMembershipStatus(), member.getBio(), List.copyOf(member.getResearchKeywords()),
                photo, photo == null ? null : photo.id(), MemberLinksResponse.from(member), member.getEmail(),
                member.isShowEmail(), member.getWebsiteUrl(), member.getLinkedinUrl(), member.getGoogleScholarUrl(),
                member.getSortOrder(), member.isVisible(), member.getUpdatedAt(), member.getVersion());
    }
}
