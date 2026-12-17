package kr.ac.syu.hnv.domain.auth.service;

import kr.ac.syu.hnv.domain.auth.entity.AdminAccount;
import kr.ac.syu.hnv.domain.auth.repository.AdminAccountRepository;
import kr.ac.syu.hnv.global.common.EntityLocker;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import kr.ac.syu.hnv.global.security.AdminPrincipal;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class AuthService {

    private static final String INITIAL_LOGIN_ID = "admin";
    private static final String INITIAL_PASSWORD = "0000";
    private static final int BCRYPT_MAX_BYTES = 72;

    private final AdminAccountRepository adminAccountRepository;
    private final LoginAttemptService loginAttemptService;
    private final EntityLocker entityLocker;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    /** 없는 계정도 같은 시간이 걸리게 해 계정 존재 여부를 숨긴다. */
    private final String dummyHash;

    public AuthService(AdminAccountRepository adminAccountRepository, LoginAttemptService loginAttemptService,
                       EntityLocker entityLocker, PasswordEncoder passwordEncoder, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.loginAttemptService = loginAttemptService;
        this.entityLocker = entityLocker;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public Optional<AdminAccount> findCurrent(AdminPrincipal principal) {
        return adminAccountRepository.findById(principal.id()).filter(account -> isCurrent(account, principal));
    }

    @Transactional(readOnly = true)
    public AdminAccount requireCurrent(AdminPrincipal principal) {
        return findCurrent(principal)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHENTICATED, "Authentication is required."));
    }

    public AuthResult authenticate(String loginId, String password, String ip) {
        LoginAttemptService.Attempt attempt = loginAttemptService.begin(loginId, ip).orElse(null);
        if (attempt == null) {
            return AuthResult.failure(ErrorCode.RATE_LIMITED);
        }
        AdminAccount account = adminAccountRepository.findExactly(loginId).orElse(null);
        if (account != null) {
            entityLocker.lockManaged(account);
        }
        boolean matches = matches(password, account == null ? dummyHash : account.getPasswordHash());
        if (!matches || account == null || !account.isActive() || !account.isAdmin()) {
            loginAttemptService.recordFailure(attempt);
            return AuthResult.failure(ErrorCode.LOGIN_FAILED);
        }
        loginAttemptService.recordSuccess(attempt);
        return AuthResult.success(account);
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
        if (!matches(currentPassword, account.getPasswordHash())) {
            loginAttemptService.recordFailure(attempt);
            return AuthResult.failure(ErrorCode.CURRENT_PASSWORD_INVALID);
        }
        if (!isAllowedPassword(newPassword) || passwordEncoder.matches(newPassword, account.getPasswordHash())) {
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
        adminAccountRepository.save(new AdminAccount(INITIAL_LOGIN_ID, passwordEncoder.encode(INITIAL_PASSWORD)));
        return true;
    }

    private static boolean isCurrent(AdminAccount account, AdminPrincipal principal) {
        return account.isActive() && account.getCredentialVersion() == principal.credentialVersion();
    }

    private boolean matches(String password, String hash) {
        return byteLength(password) <= BCRYPT_MAX_BYTES && passwordEncoder.matches(password, hash);
    }

    private static boolean isAllowedPassword(String password) {
        int length = password.codePointCount(0, password.length());
        return !password.isBlank() && length >= 8 && length <= 64
                && byteLength(password) <= BCRYPT_MAX_BYTES && !password.equals(INITIAL_PASSWORD);
    }

    private static int byteLength(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }
}
