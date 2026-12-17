package kr.ac.syu.hnv.domain.news.controller;

import kr.ac.syu.hnv.domain.news.dto.NewsArchiveResponse;
import kr.ac.syu.hnv.domain.news.dto.NewsDetailResponse;
import kr.ac.syu.hnv.domain.news.dto.NewsResponse;
import kr.ac.syu.hnv.domain.news.dto.NewsSearchCondition;
import kr.ac.syu.hnv.domain.news.entity.NewsCategory;
import kr.ac.syu.hnv.domain.news.service.NewsService;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.common.SearchParams;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/public/news")
public class NewsController {

    private final NewsService newsService;

    @GetMapping
    public PageResponse<NewsResponse> search(@RequestParam(required = false) String category,
                                             @RequestParam(required = false) String month,
                                             @RequestParam(required = false) String year,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "12") int size) {
        return newsService.searchPublic(new NewsSearchCondition(null,
                SearchParams.enumValue("category", category, NewsCategory.class), month, year, q), page, size);
    }

    @GetMapping("/archive")
    public List<NewsArchiveResponse> getArchive() {
        return newsService.getArchive();
    }

    @GetMapping("/{id}")
    public NewsDetailResponse getDetail(@PathVariable String id) {
        return newsService.getPublicDetail(id);
    }
}
