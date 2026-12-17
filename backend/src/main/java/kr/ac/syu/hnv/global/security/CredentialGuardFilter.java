package kr.ac.syu.hnv.global.security;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;
import kr.ac.syu.hnv.domain.admin.service.AdminAccountService;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import kr.ac.syu.hnv.global.exception.ProblemWriter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/** 매 요청마다 계정 상태를 다시 확인해 오래된 세션과 비밀번호 변경 전의 관리 요청을 막는다. */
@RequiredArgsConstructor
public class CredentialGuardFilter extends OncePerRequestFilter {

    private static final String ADMIN_PREFIX = "/api/v1/admin/";
    private static final Set<String> PROTECTED_PATHS =
            Set.of("/api/v1/admin", "/api/v1/auth/me", "/api/v1/auth/password", "/api/v1/auth/logout");

    private final AdminAccountService adminAccountService;

    public static boolean isAuthenticated(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    public static boolean isProtectedPath(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.startsWith(ADMIN_PREFIX) || PROTECTED_PATHS.contains(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (isAuthenticated(authentication)) {
            ErrorCode rejection = check(request, authentication);
            if (rejection != null) {
                ProblemWriter.write(response, rejection);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private ErrorCode check(HttpServletRequest request, Authentication authentication) {
        AdminAccount account = authentication.getPrincipal() instanceof AdminPrincipal principal
                ? adminAccountService.findCurrent(principal).orElse(null)
                : null;
        if (account == null) {
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            return isProtectedPath(request) ? ErrorCode.UNAUTHENTICATED : null;
        }
        if (!request.getServletPath().startsWith(ADMIN_PREFIX)) {
            return null;
        }
        if (account.isRequiresPasswordChange()) {
            return ErrorCode.PASSWORD_CHANGE_REQUIRED;
        }
        return account.isAdmin() ? null : ErrorCode.FORBIDDEN;
    }
}
