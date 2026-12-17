package kr.ac.syu.hnv.global.security;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.stereotype.Component;

import java.util.List;

/** 로그인 세션의 시작과 종료. */
@Component
@RequiredArgsConstructor
public class AdminSessionManager {

    private final HttpSessionSecurityContextRepository securityContextRepository;
    private final HttpSessionCsrfTokenRepository csrfTokenRepository;
    private final Environment environment;

    /** 로그인하면 세션 ID와 CSRF 토큰을 모두 새로 만든다. */
    public void start(AdminAccount account, HttpServletRequest request, HttpServletResponse response) {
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

    public void end(HttpServletRequest request, HttpServletResponse response) {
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
