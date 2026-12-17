package kr.ac.syu.hnv.domain.auth.service;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;
import kr.ac.syu.hnv.domain.admin.repository.AdminAccountRepository;
import kr.ac.syu.hnv.domain.admin.service.PasswordRules;
import kr.ac.syu.hnv.global.common.EntityLocker;
import kr.ac.syu.hnv.global.exception.ErrorCode;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** 로그인 확인. 계정 정보 자체는 admin 도메인이 관리한다. */
@Service
@Transactional
public class AuthService {

    private final AdminAccountRepository adminAccountRepository;
    private final LoginAttemptService loginAttemptService;
    private final EntityLocker entityLocker;
    private final PasswordEncoder passwordEncoder;
    /** 없는 계정도 같은 시간이 걸리게 해 계정 존재 여부를 숨긴다. */
    private final String dummyHash;

    public AuthService(AdminAccountRepository adminAccountRepository, LoginAttemptService loginAttemptService,
                       EntityLocker entityLocker, PasswordEncoder passwordEncoder) {
        this.adminAccountRepository = adminAccountRepository;
        this.loginAttemptService = loginAttemptService;
        this.entityLocker = entityLocker;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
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
        boolean matches = PasswordRules.fitsBcrypt(password)
                && passwordEncoder.matches(password, account == null ? dummyHash : account.getPasswordHash());
        if (!matches || account == null || !account.isActive() || !account.isAdmin()) {
            loginAttemptService.recordFailure(attempt);
            return AuthResult.failure(ErrorCode.LOGIN_FAILED);
        }
        loginAttemptService.recordSuccess(attempt);
        return AuthResult.success(account);
    }
}
