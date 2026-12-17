package kr.ac.syu.hnv.domain.admin.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
        @NotEmpty @Size(max = 128) String currentPassword,
        @NotNull @Size(max = 128) String newPassword) {
}
