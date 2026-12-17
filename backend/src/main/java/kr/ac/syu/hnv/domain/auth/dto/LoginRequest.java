package kr.ac.syu.hnv.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 32) String loginId,
        @NotEmpty @Size(max = 128) String password) {
}
