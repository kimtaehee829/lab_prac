package kr.ac.syu.hnv.domain.member.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.member.entity.MemberRole;
import kr.ac.syu.hnv.domain.member.entity.MembershipStatus;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/** 방문자용 응답. 비공개 이메일은 필드 자체를 보내지 않는다. */
public record MemberResponse(String id, String nameKo, String nameEn, MemberRole role, MembershipStatus membershipStatus,
                             String bio, List<String> researchKeywords, MediaResponse photo, MemberLinksResponse links,
                             @JsonInclude(JsonInclude.Include.NON_NULL) String email, long version) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId().toString(), member.getNameKo(), member.getNameEn(), member.getRole(),
                member.getMembershipStatus(), member.getBio(), List.copyOf(member.getResearchKeywords()),
                MediaResponse.from(member.getPhoto()), MemberLinksResponse.from(member), member.getPublicEmail(),
                member.getVersion());
    }
}
