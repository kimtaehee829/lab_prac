package kr.ac.syu.hnv.domain.organization.dto;

import kr.ac.syu.hnv.domain.member.dto.MemberResponse;
import kr.ac.syu.hnv.domain.member.entity.MemberRole;

import java.util.List;

public record OrganizationResponse(String labName, List<Group> groups) {

    public record Group(MemberRole role, String label, List<MemberResponse> members) {
    }
}
