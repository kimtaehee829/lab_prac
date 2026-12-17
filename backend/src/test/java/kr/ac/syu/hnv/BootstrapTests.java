package kr.ac.syu.hnv;

import static org.assertj.core.api.Assertions.*;
import kr.ac.syu.hnv.domain.admin.service.AdminAccountService;
import kr.ac.syu.hnv.domain.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;

class BootstrapTests {
    @Test void explicitNonWebBootstrapCreatesOnceAndNormalStartupDoesNotCreate() {
        try(var normal=new SpringApplicationBuilder(HnVApplication.class).web(WebApplicationType.NONE).profiles("test")
                .run("--spring.datasource.url=jdbc:h2:mem:normal;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")) {
            assertThat(normal.getBean(JdbcTemplate.class).queryForObject("SELECT COUNT(*) FROM admin_account",Long.class)).isZero();
        }
        try(var bootstrap=new SpringApplicationBuilder(HnVApplication.class).web(WebApplicationType.NONE).profiles("test")
                .run("--spring.datasource.url=jdbc:h2:mem:bootstrap;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","--hnv.bootstrap-admin=true")) {
            var sql=bootstrap.getBean(JdbcTemplate.class); var service=bootstrap.getBean(AuthService.class);
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM admin_account",Long.class)).isEqualTo(1);
            assertThat(sql.queryForObject("SELECT requires_password_change FROM admin_account",Boolean.class)).isTrue();
            assertThat(bootstrap.getBean(AdminAccountService.class).bootstrap()).isFalse();
            assertThat(service.authenticate("admin","0000","127.0.0.1").error()).isNull();
        }
    }
}
