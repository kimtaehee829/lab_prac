package kr.ac.syu.hnv.domain.theme.controller;

import kr.ac.syu.hnv.domain.theme.dto.AdminThemeDetailResponse;
import kr.ac.syu.hnv.domain.theme.dto.AdminThemeResponse;
import kr.ac.syu.hnv.domain.theme.dto.ThemeRequest;
import kr.ac.syu.hnv.domain.theme.service.ThemeService;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.common.SearchParams;
import kr.ac.syu.hnv.global.common.OrderRequest;
import kr.ac.syu.hnv.global.common.OrderResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
@RequestMapping("/api/v1/admin/themes")
public class AdminThemeController {

    private final ThemeService themeService;

    @PutMapping("/order")
    public OrderResponse reorder(@RequestBody @Valid OrderRequest request) {
        return themeService.reorder(request);
    }

    @GetMapping
    public PageResponse<AdminThemeResponse> search(@RequestParam(required = false) String isVisible,
                                                   @RequestParam(required = false) String q,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "12") int size) {
        return themeService.searchAdmin(SearchParams.booleanValue("isVisible", isVisible), q, page, size);
    }

    @GetMapping("/{id}")
    public AdminThemeDetailResponse getDetail(@PathVariable String id) {
        return themeService.getAdminDetail(id);
    }

    @PostMapping
    public ResponseEntity<AdminThemeDetailResponse> create(@RequestBody @Valid ThemeRequest request) {
        AdminThemeDetailResponse created = themeService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/admin/themes/" + created.theme().id())).body(created);
    }

    @PutMapping("/{id}")
    public AdminThemeDetailResponse update(@PathVariable String id, @RequestBody @Valid ThemeRequest request) {
        return themeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @RequestParam long version) {
        themeService.delete(id, version);
        return ResponseEntity.noContent().build();
    }
}
