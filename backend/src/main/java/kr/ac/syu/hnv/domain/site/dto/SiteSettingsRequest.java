package kr.ac.syu.hnv.domain.site.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SiteSettingsRequest(
        @NotBlank @Size(max = 100) String labName,
        @NotBlank @Size(max = 200) String affiliation,
        @NotBlank @Size(max = 150) String headline,
        @NotBlank @Size(max = 3000) String introduction,
        String heroImageId,
        @Size(max = 300) String heroImageAlt,
        @Size(max = 3) List<String> featuredThemeIds,
        @Size(max = 3) List<String> featuredNewsIds,
        @NotNull @PositiveOrZero Long version) {
}
