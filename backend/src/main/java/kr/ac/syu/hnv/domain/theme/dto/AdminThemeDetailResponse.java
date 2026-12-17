package kr.ac.syu.hnv.domain.theme.dto;

import kr.ac.syu.hnv.domain.member.dto.AdminMemberResponse;
import kr.ac.syu.hnv.domain.attachment.dto.AttachmentResponse;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.theme.entity.Theme;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record AdminThemeDetailResponse(@JsonUnwrapped AdminThemeResponse theme, List<AdminMemberResponse> members, List<AttachmentResponse> attachments) {

    public static AdminThemeDetailResponse from(Theme theme) {
        return new AdminThemeDetailResponse(AdminThemeResponse.from(theme), theme.getMembers().stream()
                .filter(Member::isLive)
                .map(AdminMemberResponse::from)
                .toList(), theme.getAttachments().stream().filter(Attachment::isLive).map(AttachmentResponse::admin).toList());
    }
}
