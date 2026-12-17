package kr.ac.syu.hnv.domain.organization.service;

import kr.ac.syu.hnv.domain.member.dto.MemberResponse;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.member.entity.MemberRole;
import kr.ac.syu.hnv.domain.member.entity.MembershipStatus;
import kr.ac.syu.hnv.domain.member.repository.MemberRepository;
import kr.ac.syu.hnv.domain.organization.dto.OrganizationResponse;
import kr.ac.syu.hnv.domain.site.repository.SiteSettingsRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/** 공개된 현재 구성원을 역할별로 묶는다. 별도 팀 데이터는 없다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganizationService {

    private final MemberRepository memberRepository;
    private final SiteSettingsRepository siteSettingsRepository;

    public OrganizationResponse getOrganization() {
        List<Member> members = memberRepository.findAllByDeletedAtIsNull().stream()
                .filter(Member::isPublic)
                .filter(member -> member.getMembershipStatus() == MembershipStatus.CURRENT)
                .sorted(Member.DISPLAY_ORDER)
                .toList();
        List<OrganizationResponse.Group> groups = Arrays.stream(MemberRole.values())
                .map(role -> new OrganizationResponse.Group(role, role.getGroupLabel(), members.stream()
                        .filter(member -> member.getRole() == role)
                        .map(MemberResponse::from)
                        .toList()))
                .toList();
        return new OrganizationResponse(siteSettingsRepository.getCurrent().getLabName(), groups);
    }
}
