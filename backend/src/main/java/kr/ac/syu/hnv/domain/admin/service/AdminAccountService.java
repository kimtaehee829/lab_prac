package kr.ac.syu.hnv.domain.admin.service;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;
import kr.ac.syu.hnv.domain.admin.repository.AdminAccountRepository;
import kr.ac.syu.hnv.domain.auth.service.AuthResult;
import kr.ac.syu.hnv.domain.auth.service.LoginAttemptService;
import kr.ac.syu.hnv.global.common.EntityLocker;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import kr.ac.syu.hnv.global.security.AdminPrincipal;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

/** 관리자 계정의 조회, 비밀번호 변경, 최초 생성. 로그인은 AuthService가 처리한다. */
@Service
@Transactional
@RequiredArgsConstructor
public class AdminAccountService {

    private static final String INITIAL_LOGIN_ID = "admin";

    private final AdminAccountRepository adminAccountRepository;
    private final LoginAttemptService loginAttemptService;
    private final EntityLocker entityLocker;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Optional<AdminAccount> findCurrent(AdminPrincipal principal) {
        return adminAccountRepository.findById(principal.id()).filter(account -> isCurrent(account, principal));
    }

    @Transactional(readOnly = true)
    public AdminAccount requireCurrent(AdminPrincipal principal) {
        return findCurrent(principal)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHENTICATED, "Authentication is required."));
    }

    public AuthResult changePassword(AdminPrincipal principal, String currentPassword, String newPassword, String ip) {
        LoginAttemptService.Attempt attempt = loginAttemptService.begin(principal.loginId(), ip).orElse(null);
        if (attempt == null) {
            return AuthResult.failure(ErrorCode.RATE_LIMITED);
        }
        AdminAccount account = entityLocker.lock(AdminAccount.class, principal.id());
        if (account == null || !isCurrent(account, principal)) {
            return AuthResult.failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!PasswordRules.fitsBcrypt(currentPassword)
                || !passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
            loginAttemptService.recordFailure(attempt);
            return AuthResult.failure(ErrorCode.CURRENT_PASSWORD_INVALID);
        }
        if (!PasswordRules.isAllowed(newPassword) || passwordEncoder.matches(newPassword, account.getPasswordHash())) {
            return AuthResult.failure(ErrorCode.PASSWORD_POLICY_VIOLATION);
        }
        account.changePassword(passwordEncoder.encode(newPassword), clock.instant());
        loginAttemptService.recordSuccess(attempt);
        return AuthResult.success(account);
    }

    /** 최초 관리자를 만든다. 이미 있으면 아무것도 바꾸지 않고 false를 반환한다. */
    public boolean bootstrap() {
        loginAttemptService.lockAll();
        if (adminAccountRepository.findByLoginId(INITIAL_LOGIN_ID).isPresent()) {
            return false;
        }
        adminAccountRepository.save(new AdminAccount(INITIAL_LOGIN_ID, passwordEncoder.encode(PasswordRules.INITIAL_PASSWORD)));
        return true;
    }

    private static boolean isCurrent(AdminAccount account, AdminPrincipal principal) {
        return account.isActive() && account.getCredentialVersion() == principal.credentialVersion();
    }
}
