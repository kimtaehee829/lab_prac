package kr.ac.syu.hnv.domain.member.controller;

import kr.ac.syu.hnv.domain.member.dto.AdminMemberResponse;
import kr.ac.syu.hnv.domain.member.dto.MemberRequest;
import kr.ac.syu.hnv.domain.member.entity.MemberRole;
import kr.ac.syu.hnv.domain.member.entity.MembershipStatus;
import kr.ac.syu.hnv.domain.member.service.MemberService;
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
@RequestMapping("/api/v1/admin/members")
public class AdminMemberController {

    private final MemberService memberService;

    @PutMapping("/order")
    public OrderResponse reorder(@RequestBody @Valid OrderRequest request) {
        return memberService.reorder(request);
    }

    @GetMapping
    public PageResponse<AdminMemberResponse> search(@RequestParam(required = false) String membershipStatus,
                                                    @RequestParam(required = false) String role,
                                                    @RequestParam(required = false) String isVisible,
                                                    @RequestParam(required = false) String q,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "12") int size) {
        return memberService.searchAdmin(
                SearchParams.enumValue("membershipStatus", membershipStatus, MembershipStatus.class),
                SearchParams.enumValue("role", role, MemberRole.class),
                SearchParams.booleanValue("isVisible", isVisible), q, page, size);
    }

    @GetMapping("/{id}")
    public AdminMemberResponse getDetail(@PathVariable String id) {
        return memberService.getAdminDetail(id);
    }

    @PostMapping
    public ResponseEntity<AdminMemberResponse> create(@RequestBody @Valid MemberRequest request) {
        AdminMemberResponse created = memberService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/admin/members/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public AdminMemberResponse update(@PathVariable String id, @RequestBody @Valid MemberRequest request) {
        return memberService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @RequestParam long version) {
        memberService.delete(id, version);
        return ResponseEntity.noContent().build();
    }
}
