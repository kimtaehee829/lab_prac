package kr.ac.syu.hnv.domain.media.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record MediaUpdateRequest(
        @Size(max = 300) String altText,
        @Size(max = 500) String sourceCredit,
        @NotNull @PositiveOrZero Long version) {
}
