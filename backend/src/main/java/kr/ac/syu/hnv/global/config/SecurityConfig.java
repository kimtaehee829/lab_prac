package kr.ac.syu.hnv.global.config;

import kr.ac.syu.hnv.domain.admin.service.AdminAccountService;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import kr.ac.syu.hnv.global.exception.ProblemWriter;
import kr.ac.syu.hnv.global.security.CredentialGuardFilter;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.session.web.http.DefaultCookieSerializer;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /** Spring Boot가 기본 계정을 만들지 않게 한다. 로그인은 AuthService가 처리한다. */
    @Bean
    public UserDetailsService noGeneratedAccount() {
        return name -> {
            throw new UsernameNotFoundException("Account not found");
        };
    }

    @Bean
    public HttpSessionSecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public HttpSessionCsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    public DefaultCookieSerializer cookieSerializer(Environment environment) {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setCookieName(environment.getProperty("server.servlet.session.cookie.name", "__Host-HNVSESSION"));
        serializer.setUseSecureCookie(environment.getProperty("server.servlet.session.cookie.secure", Boolean.class, true));
        serializer.setUseHttpOnlyCookie(true);
        serializer.setSameSite("Lax");
        serializer.setCookiePath("/");
        return serializer;
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public SecurityFilterChain securityFilterChain(HttpSecurity http, AdminAccountService adminAccountService,
                                                   HttpSessionSecurityContextRepository securityContextRepository,
                                                   HttpSessionCsrfTokenRepository csrfTokenRepository) throws Exception {
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName("_csrf");

        http
                .securityContext(context -> context
                        .securityContextRepository(securityContextRepository)
                        .requireExplicitSave(true))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(csrfHandler))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/api/v1/public/**", "/api/v1/auth/csrf", "/media/**").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/v1/public/attachments/*/download").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers("/api/v1/auth/me", "/api/v1/auth/password", "/api/v1/auth/logout").authenticated()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, e) ->
                                ProblemWriter.write(response, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((request, response, e) ->
                                ProblemWriter.write(response, accessDeniedCode(request, e))))
                .requestCache(cache -> cache.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .addFilterBefore(new CredentialGuardFilter(adminAccountService), CsrfFilter.class);
        return http.build();
    }

    /** CSRF 검사가 인증 검사보다 먼저 실행되므로, 보호 경로의 미로그인 요청은 여기서 401로 바꾼다. */
    private static ErrorCode accessDeniedCode(HttpServletRequest request, AccessDeniedException e) {
        if (!(e instanceof CsrfException)) {
            return ErrorCode.FORBIDDEN;
        }
        boolean anonymous = !CredentialGuardFilter.isAuthenticated(SecurityContextHolder.getContext().getAuthentication());
        return anonymous && CredentialGuardFilter.isProtectedPath(request)
                ? ErrorCode.UNAUTHENTICATED
                : ErrorCode.CSRF_INVALID;
    }
}
