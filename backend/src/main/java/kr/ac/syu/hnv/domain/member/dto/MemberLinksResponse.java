package kr.ac.syu.hnv.domain.member.dto;

import kr.ac.syu.hnv.domain.member.entity.Member;

import com.fasterxml.jackson.annotation.JsonInclude;

/** 값이 있는 링크만 보낸다. 화면은 이 값으로 아이콘을 만든다. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MemberLinksResponse(String websiteUrl, String linkedinUrl, String googleScholarUrl) {

    public static MemberLinksResponse from(Member member) {
        return new MemberLinksResponse(member.getWebsiteUrl(), member.getLinkedinUrl(), member.getGoogleScholarUrl());
    }
}
