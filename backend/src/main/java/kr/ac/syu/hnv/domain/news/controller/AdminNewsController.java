package kr.ac.syu.hnv.domain.news.controller;

import kr.ac.syu.hnv.domain.news.dto.AdminNewsDetailResponse;
import kr.ac.syu.hnv.domain.news.dto.AdminNewsResponse;
import kr.ac.syu.hnv.domain.news.dto.NewsRequest;
import kr.ac.syu.hnv.domain.news.dto.NewsSearchCondition;
import kr.ac.syu.hnv.domain.news.dto.NewsStatusRequest;
import kr.ac.syu.hnv.domain.news.entity.NewsCategory;
import kr.ac.syu.hnv.domain.news.entity.NewsStatus;
import kr.ac.syu.hnv.domain.news.service.NewsService;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.common.SearchParams;
import kr.ac.syu.hnv.global.security.AdminPrincipal;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/news")
public class AdminNewsController {

    private final NewsService newsService;

    @GetMapping
    public PageResponse<AdminNewsResponse> search(@RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String category,
                                                  @RequestParam(required = false) String month,
                                                  @RequestParam(required = false) String year,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "12") int size) {
        return newsService.searchAdmin(new NewsSearchCondition(
                SearchParams.enumValue("status", status, NewsStatus.class),
                SearchParams.enumValue("category", category, NewsCategory.class), month, year, q), page, size);
    }

    @GetMapping("/{id}")
    public AdminNewsDetailResponse getDetail(@PathVariable String id) {
        return newsService.getAdminDetail(id);
    }

    @PostMapping
    public ResponseEntity<AdminNewsDetailResponse> create(@AuthenticationPrincipal AdminPrincipal principal,
                                                          @RequestBody @Valid NewsRequest request) {
        AdminNewsDetailResponse created = newsService.create(request, principal);
        return ResponseEntity.created(URI.create("/api/v1/admin/news/" + created.news().id())).body(created);
    }

    @PutMapping("/{id}")
    public AdminNewsDetailResponse update(@AuthenticationPrincipal AdminPrincipal principal, @PathVariable String id,
                                          @RequestBody @Valid NewsRequest request) {
        return newsService.update(id, request, principal);
    }

    @PatchMapping("/{id}/status")
    public AdminNewsDetailResponse changeStatus(@AuthenticationPrincipal AdminPrincipal principal, @PathVariable String id,
                                                @RequestBody @Valid NewsStatusRequest request) {
        return newsService.changeStatus(id, request, principal);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @RequestParam long version) {
        newsService.delete(id, version);
        return ResponseEntity.noContent().build();
    }
}
