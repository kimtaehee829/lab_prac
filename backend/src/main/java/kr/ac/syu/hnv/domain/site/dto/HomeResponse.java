package kr.ac.syu.hnv.domain.site.dto;

import kr.ac.syu.hnv.domain.news.dto.NewsResponse;
import kr.ac.syu.hnv.domain.theme.dto.ThemeResponse;

import java.util.List;

public record HomeResponse(SiteResponse site, List<ThemeResponse> themes, String latestNewsMonth,
                           List<NewsResponse> news) {
}
