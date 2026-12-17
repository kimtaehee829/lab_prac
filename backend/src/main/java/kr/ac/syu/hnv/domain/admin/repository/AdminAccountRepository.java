package kr.ac.syu.hnv.domain.admin.repository;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdminAccountRepository extends JpaRepository<AdminAccount, Long> {

    Optional<AdminAccount> findByLoginId(String loginId);

    /** DB 정렬 규칙이 대소문자를 같게 보더라도 로그인 ID는 정확히 일치해야 한다. */
    default Optional<AdminAccount> findExactly(String loginId) {
        return findByLoginId(loginId).filter(account -> account.getLoginId().equals(loginId));
    }
}
