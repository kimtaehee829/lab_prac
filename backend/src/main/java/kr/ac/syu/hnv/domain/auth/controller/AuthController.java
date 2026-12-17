package kr.ac.syu.hnv.domain.auth.controller;

import kr.ac.syu.hnv.domain.admin.dto.AdminAccountResponse;
import kr.ac.syu.hnv.domain.auth.dto.CsrfResponse;
import kr.ac.syu.hnv.domain.auth.dto.LoginRequest;
import kr.ac.syu.hnv.domain.auth.service.AuthResult;
import kr.ac.syu.hnv.domain.auth.service.AuthService;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import kr.ac.syu.hnv.global.security.AdminSessionManager;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AdminSessionManager adminSessionManager;

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName());
    }

    @PostMapping("/login")
    public AdminAccountResponse login(@RequestBody @Valid LoginRequest body,
                                 HttpServletRequest request, HttpServletResponse response) {
        AuthResult result = authService.authenticate(body.loginId(), body.password(), request.getRemoteAddr());
        if (result.isFailure()) {
            throw new CustomException(result.error(), result.error() == ErrorCode.RATE_LIMITED
                    ? "Too many attempts. Try again later."
                    : "Login failed.");
        }
        adminSessionManager.start(result.account(), request, response);
        return AdminAccountResponse.from(result.account());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        adminSessionManager.end(request, response);
        return ResponseEntity.noContent().build();
    }
}
