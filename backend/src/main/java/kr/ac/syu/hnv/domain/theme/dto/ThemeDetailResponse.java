package kr.ac.syu.hnv.domain.theme.dto;

import kr.ac.syu.hnv.domain.member.dto.MemberResponse;
import kr.ac.syu.hnv.domain.attachment.dto.AttachmentResponse;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.news.dto.NewsResponse;
import kr.ac.syu.hnv.domain.theme.entity.Theme;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record ThemeDetailResponse(@JsonUnwrapped ThemeResponse theme, List<MemberResponse> members,
                                  List<NewsResponse> news, List<AttachmentResponse> attachments) {

    /** 숨기거나 삭제한 연구원은 제외한다. */
    public static ThemeDetailResponse of(Theme theme, List<NewsResponse> news) {
        List<MemberResponse> members = theme.getMembers().stream()
                .filter(Member::isPublic)
                .map(MemberResponse::from)
                .toList();
        return new ThemeDetailResponse(ThemeResponse.from(theme), members, news,
                theme.getAttachments().stream().filter(Attachment::isLive).map(AttachmentResponse::publicFile).toList());
    }
}
