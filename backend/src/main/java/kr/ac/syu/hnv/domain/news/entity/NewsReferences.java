package kr.ac.syu.hnv.domain.news.entity;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.theme.entity.Theme;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 잠금과 검증을 마친 연결 대상. */
public record NewsReferences(Media coverImage, List<Media> bodyImages, List<Member> members, List<Theme> themes) {
    public Map<String, String> managedImageUrls() {
        return bodyImages.stream().filter(Media::isLive).filter(media -> media.getId() != null)
                .collect(Collectors.toMap(media -> media.getId().toString(), Media::getUrl));
    }
}
