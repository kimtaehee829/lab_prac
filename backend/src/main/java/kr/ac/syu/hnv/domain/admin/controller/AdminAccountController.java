package kr.ac.syu.hnv.domain.admin.controller;

import kr.ac.syu.hnv.domain.admin.dto.AdminAccountResponse;
import kr.ac.syu.hnv.domain.admin.dto.PasswordChangeRequest;
import kr.ac.syu.hnv.domain.admin.service.AdminAccountService;
import kr.ac.syu.hnv.domain.auth.service.AuthResult;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.security.AdminPrincipal;
import kr.ac.syu.hnv.global.security.AdminSessionManager;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인한 관리자 본인의 계정. 주소는 프론트와 약속한 /auth 아래를 유지한다. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AdminAccountController {

    private final AdminAccountService adminAccountService;
    private final AdminSessionManager adminSessionManager;

    @GetMapping("/me")
    public AdminAccountResponse me(@AuthenticationPrincipal AdminPrincipal principal) {
        return AdminAccountResponse.from(adminAccountService.requireCurrent(principal));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal AdminPrincipal principal,
                                               @RequestBody @Valid PasswordChangeRequest body,
                                               HttpServletRequest request, HttpServletResponse response) {
        AuthResult result = adminAccountService.changePassword(principal, body.currentPassword(), body.newPassword(),
                request.getRemoteAddr());
        if (result.isFailure()) {
            throw new CustomException(result.error(), "Password change could not be completed.");
        }
        adminSessionManager.end(request, response);
        return ResponseEntity.noContent().build();
    }
}
