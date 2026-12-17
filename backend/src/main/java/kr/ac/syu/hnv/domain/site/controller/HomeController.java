package kr.ac.syu.hnv.domain.site.controller;

import kr.ac.syu.hnv.domain.site.dto.HomeResponse;
import kr.ac.syu.hnv.domain.site.service.SiteService;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/public/home")
public class HomeController {

    private final SiteService siteService;

    @GetMapping
    public HomeResponse getHome() {
        return siteService.getHome();
    }
}
