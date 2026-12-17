package kr.ac.syu.hnv.domain.news.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.attachment.dto.AttachmentResponse;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.dto.MemberResponse;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.theme.dto.ThemeResponse;
import kr.ac.syu.hnv.domain.theme.entity.Theme;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record NewsDetailResponse(@JsonUnwrapped NewsResponse news, List<MediaResponse> bodyImages,
                                 List<MemberResponse> members, List<ThemeResponse> themes, List<AttachmentResponse> attachments) {

    /** 숨기거나 삭제한 연구원·테마는 제외한다. */
    public static NewsDetailResponse from(News news) {
        return new NewsDetailResponse(NewsResponse.from(news),
                news.getBodyImages().stream().filter(Media::isLive).map(MediaResponse::from).toList(),
                news.getMembers().stream().filter(Member::isPublic).map(MemberResponse::from).toList(),
                news.getThemes().stream().filter(Theme::isPublic).map(ThemeResponse::from).toList(),
                news.getAttachments().stream().filter(Attachment::isLive).map(AttachmentResponse::publicFile).toList());
    }
}
