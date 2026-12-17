package kr.ac.syu.hnv.domain.member.controller;

import kr.ac.syu.hnv.domain.member.dto.MemberDetailResponse;
import kr.ac.syu.hnv.domain.member.dto.MemberResponse;
import kr.ac.syu.hnv.domain.member.entity.MemberRole;
import kr.ac.syu.hnv.domain.member.entity.MembershipStatus;
import kr.ac.syu.hnv.domain.member.service.MemberService;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.common.SearchParams;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/public/members")
public class MemberController {

    private final MemberService memberService;

    @GetMapping
    public PageResponse<MemberResponse> search(@RequestParam(required = false) String membershipStatus,
                                               @RequestParam(required = false) String role,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "12") int size) {
        return memberService.searchPublic(
                SearchParams.enumValue("membershipStatus", membershipStatus, MembershipStatus.class),
                SearchParams.enumValue("role", role, MemberRole.class), q, page, size);
    }

    @GetMapping("/{id}")
    public MemberDetailResponse getDetail(@PathVariable String id) {
        return memberService.getPublicDetail(id);
    }
}
