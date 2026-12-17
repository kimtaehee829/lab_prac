package kr.ac.syu.hnv.domain.news.entity;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.theme.entity.Theme;

import java.util.List;

/** 잠금과 검증을 마친 연결 대상. */
public record NewsReferences(Media coverImage, List<Media> bodyImages, List<Member> members, List<Theme> themes) {
}
