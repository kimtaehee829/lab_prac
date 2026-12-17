package kr.ac.syu.hnv.domain.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@Table(name = "admin_account")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminAccount {

    private static final String ADMIN_ROLE = "ADMIN";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String loginId;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 20)
    private String role = ADMIN_ROLE;

    private boolean active = true;

    private boolean requiresPasswordChange = true;

    private Instant passwordChangedAt;

    private long credentialVersion;

    @Version
    private long version;

    public AdminAccount(String loginId, String passwordHash) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
    }

    public boolean isAdmin() {
        return ADMIN_ROLE.equals(role);
    }

    /** credentialVersion이 오르면 이전에 만든 모든 세션이 다음 요청에서 거부된다. */
    public void changePassword(String newPasswordHash, Instant now) {
        passwordHash = newPasswordHash;
        requiresPasswordChange = false;
        passwordChangedAt = now;
        credentialVersion++;
    }
}
