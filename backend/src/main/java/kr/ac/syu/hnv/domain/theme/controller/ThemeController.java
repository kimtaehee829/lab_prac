package kr.ac.syu.hnv.domain.theme.controller;

import kr.ac.syu.hnv.domain.theme.dto.ThemeDetailResponse;
import kr.ac.syu.hnv.domain.theme.dto.ThemeResponse;
import kr.ac.syu.hnv.domain.theme.service.ThemeService;
import kr.ac.syu.hnv.global.common.PageResponse;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/public/themes")
public class ThemeController {

    private final ThemeService themeService;

    @GetMapping
    public PageResponse<ThemeResponse> search(@RequestParam(required = false) String q,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "12") int size) {
        return themeService.searchPublic(q, page, size);
    }

    @GetMapping("/{id}")
    public ThemeDetailResponse getDetail(@PathVariable String id) {
        return themeService.getPublicDetail(id);
    }
}
