package kr.ac.syu.hnv.domain.member.dto;

import kr.ac.syu.hnv.domain.news.dto.NewsResponse;
import kr.ac.syu.hnv.domain.theme.dto.ThemeResponse;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record MemberDetailResponse(@JsonUnwrapped MemberResponse member, List<ThemeResponse> themes,
                                   List<NewsResponse> news) {
}
