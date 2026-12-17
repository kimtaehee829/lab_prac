package kr.ac.syu.hnv.global.config;

import kr.ac.syu.hnv.domain.admin.service.AdminAccountService;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** hnv.bootstrap-admin=true로 실행할 때만 최초 관리자를 만든다. 일반 실행에서는 동작하지 않는다. */
@Configuration
public class AdminBootstrapConfig {

    @Bean
    @ConditionalOnProperty(name = "hnv.bootstrap-admin", havingValue = "true")
    public ApplicationRunner adminBootstrapRunner(AdminAccountService adminAccountService) {
        return args -> {
            boolean created = adminAccountService.bootstrap();
            System.out.println(created
                    ? "Initial administrator created; password change is required before publication."
                    : "Administrator already exists; no credentials were changed.");
        };
    }
}
