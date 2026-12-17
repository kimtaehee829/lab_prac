package kr.ac.syu.hnv.domain.site.controller;

import kr.ac.syu.hnv.domain.site.dto.AdminSiteSettingsResponse;
import kr.ac.syu.hnv.domain.site.dto.SiteSettingsRequest;
import kr.ac.syu.hnv.domain.site.service.SiteService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/site-settings")
public class AdminSiteSettingsController {

    private final SiteService siteService;

    @GetMapping
    public AdminSiteSettingsResponse getSettings() {
        return siteService.getSettings();
    }

    @PutMapping
    public AdminSiteSettingsResponse updateSettings(@RequestBody @Valid SiteSettingsRequest request) {
        return siteService.updateSettings(request);
    }
}
