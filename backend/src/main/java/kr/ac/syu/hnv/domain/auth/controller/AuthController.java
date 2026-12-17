package kr.ac.syu.hnv.domain.auth.controller;

import kr.ac.syu.hnv.domain.auth.dto.AccountResponse;
import kr.ac.syu.hnv.domain.auth.dto.CsrfResponse;
import kr.ac.syu.hnv.domain.auth.dto.LoginRequest;
import kr.ac.syu.hnv.domain.auth.dto.PasswordChangeRequest;
import kr.ac.syu.hnv.domain.auth.entity.AdminAccount;
import kr.ac.syu.hnv.domain.auth.service.AuthResult;
import kr.ac.syu.hnv.domain.auth.service.AuthService;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import kr.ac.syu.hnv.global.security.AdminPrincipal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final HttpSessionSecurityContextRepository securityContextRepository;
    private final HttpSessionCsrfTokenRepository csrfTokenRepository;
    private final Environment environment;

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName());
    }

    @PostMapping("/login")
    public AccountResponse login(@RequestBody @Valid LoginRequest body,
                                 HttpServletRequest request, HttpServletResponse response) {
        AuthResult result = authService.authenticate(body.loginId(), body.password(), request.getRemoteAddr());
        if (result.isFailure()) {
            throw new CustomException(result.error(), result.error() == ErrorCode.RATE_LIMITED
                    ? "Too many attempts. Try again later."
                    : "Login failed.");
        }
        startSession(result.account(), request, response);
        return AccountResponse.from(result.account());
    }

    @GetMapping("/me")
    public AccountResponse me(@AuthenticationPrincipal AdminPrincipal principal) {
        return AccountResponse.from(authService.requireCurrent(principal));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal AdminPrincipal principal,
                                               @RequestBody @Valid PasswordChangeRequest body,
                                               HttpServletRequest request, HttpServletResponse response) {
        AuthResult result = authService.changePassword(principal, body.currentPassword(), body.newPassword(),
                request.getRemoteAddr());
        if (result.isFailure()) {
            throw new CustomException(result.error(), "Password change could not be completed.");
        }
        endSession(request, response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        endSession(request, response);
        return ResponseEntity.noContent().build();
    }

    /** 로그인하면 세션 ID와 CSRF 토큰을 모두 새로 만든다. */
    private void startSession(AdminAccount account, HttpServletRequest request, HttpServletResponse response) {
        request.getSession(true);
        request.changeSessionId();
        AdminPrincipal principal = new AdminPrincipal(account.getId(), account.getLoginId(), account.getCredentialVersion());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole()))));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        csrfTokenRepository.saveToken(null, request, response);
    }

    private void endSession(HttpServletRequest request, HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        ResponseCookie expired = ResponseCookie
                .from(environment.getProperty("server.servlet.session.cookie.name", "__Host-HNVSESSION"), "")
                .path("/")
                .httpOnly(true)
                .secure(environment.getProperty("server.servlet.session.cookie.secure", Boolean.class, true))
                .sameSite("Lax")
                .maxAge(0)
                .build();
        response.addHeader("Set-Cookie", expired.toString());
    }
}
