package kr.ac.syu.hnv.domain.news.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.attachment.dto.AttachmentResponse;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.dto.AdminMemberResponse;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.theme.dto.AdminThemeResponse;
import kr.ac.syu.hnv.domain.theme.entity.Theme;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record AdminNewsDetailResponse(@JsonUnwrapped AdminNewsResponse news, List<MediaResponse> bodyImages,
                                      List<AdminMemberResponse> members, List<AdminThemeResponse> themes, List<AttachmentResponse> attachments) {

    public static AdminNewsDetailResponse from(News news) {
        return new AdminNewsDetailResponse(AdminNewsResponse.from(news),
                news.getBodyImages().stream().filter(Media::isLive).map(MediaResponse::from).toList(),
                news.getMembers().stream().filter(Member::isLive).map(AdminMemberResponse::from).toList(),
                news.getThemes().stream().filter(Theme::isLive).map(AdminThemeResponse::from).toList(),
                news.getAttachments().stream().filter(Attachment::isLive).map(AttachmentResponse::admin).toList());
    }
}
