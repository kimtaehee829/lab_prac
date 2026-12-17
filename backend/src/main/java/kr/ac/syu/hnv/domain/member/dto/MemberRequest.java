package kr.ac.syu.hnv.domain.member.dto;

import kr.ac.syu.hnv.domain.member.entity.MemberRole;
import kr.ac.syu.hnv.domain.member.entity.MembershipStatus;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public record MemberRequest(
        @NotBlank @Size(max = 100) String nameKo,
        @Size(max = 100) String nameEn,
        @NotNull MemberRole role,
        @NotNull MembershipStatus membershipStatus,
        @Size(max = 5000) String bio,
        @Size(max = 10) List<@NotBlank @Size(max = 50) String> researchKeywords,
        String photoId,
        @Email @Size(max = 254) String email,
        boolean showEmail,
        @Size(max = 2048) String websiteUrl,
        @Size(max = 2048) String linkedinUrl,
        @Size(max = 2048) String googleScholarUrl,
        @Min(0) @Max(9999) Integer sortOrder,
        boolean isVisible,
        @PositiveOrZero Long version) {
}
