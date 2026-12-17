package kr.ac.syu.hnv.domain.organization.controller;

import kr.ac.syu.hnv.domain.organization.dto.OrganizationResponse;
import kr.ac.syu.hnv.domain.organization.service.OrganizationService;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/public/organization")
public class OrganizationController {

    private final OrganizationService organizationService;

    @GetMapping
    public OrganizationResponse getOrganization() {
        return organizationService.getOrganization();
    }
}
