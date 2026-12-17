package kr.ac.syu.hnv;

import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.session.web.http.DefaultCookieSerializer;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
    @Bean UserDetailsService noGeneratedAccount() { return name->{throw new UsernameNotFoundException("Account not found");}; }
    @Bean HttpSessionSecurityContextRepository contexts() { return new HttpSessionSecurityContextRepository(); }
    @Bean HttpSessionCsrfTokenRepository csrfTokens() { return new HttpSessionCsrfTokenRepository(); }
    @Bean DefaultCookieSerializer cookieSerializer(Environment env) {
        var c=new DefaultCookieSerializer(); c.setCookieName(env.getProperty("server.servlet.session.cookie.name","__Host-HNVSESSION"));
        c.setUseSecureCookie(env.getProperty("server.servlet.session.cookie.secure",Boolean.class,true));
        c.setUseHttpOnlyCookie(true); c.setSameSite("Lax"); c.setCookiePath("/"); return c;
    }
    static boolean authenticated(Authentication a) { return a!=null&&a.isAuthenticated()&&!(a instanceof AnonymousAuthenticationToken); }
    static boolean protectedPath(HttpServletRequest r) {
        String path=r.getServletPath();
        return path.equals("/api/v1/admin") || path.startsWith("/api/v1/admin/") || path.equals("/api/v1/auth/me") || path.equals("/api/v1/auth/password") || path.equals("/api/v1/auth/logout");
    }
    @Bean @ConditionalOnWebApplication(type=ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain chain(HttpSecurity http,AuthService accounts,HttpSessionSecurityContextRepository contexts,HttpSessionCsrfTokenRepository csrf) throws Exception {
        var requestHandler=new CsrfTokenRequestAttributeHandler(); requestHandler.setCsrfRequestAttributeName("_csrf");
        http.securityContext(c->c.securityContextRepository(contexts).requireExplicitSave(true))
            .csrf(c->c.csrfTokenRepository(csrf).csrfTokenRequestHandler(requestHandler))
            .authorizeHttpRequests(a->a
                .requestMatchers(HttpMethod.GET,"/api/v1/public/**","/api/v1/auth/csrf","/media/**").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/v1/auth/login").permitAll()
                .requestMatchers("/api/v1/auth/me","/api/v1/auth/password","/api/v1/auth/logout").authenticated()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN").anyRequest().denyAll())
            .exceptionHandling(e->e.authenticationEntryPoint((r,s,x)->ApiProblem.write(s,401,"UNAUTHENTICATED"))
                .accessDeniedHandler((r,s,x)->{
                    boolean anonymous=!authenticated(SecurityContextHolder.getContext().getAuthentication());
                    if(x instanceof CsrfException) ApiProblem.write(s,anonymous&&protectedPath(r)?401:403,anonymous&&protectedPath(r)?"UNAUTHENTICATED":"CSRF_INVALID");
                    else ApiProblem.write(s,403,"FORBIDDEN");
                }))
            .requestCache(c->c.disable()).httpBasic(c->c.disable()).formLogin(c->c.disable()).logout(c->c.disable())
            .addFilterBefore(new CredentialGuard(accounts),CsrfFilter.class);
        return http.build();
    }
    static class CredentialGuard extends OncePerRequestFilter {
        final AuthService accounts;
        CredentialGuard(AuthService accounts) { this.accounts=accounts; }
        @Override protected void doFilterInternal(HttpServletRequest r,HttpServletResponse s,FilterChain chain) throws ServletException,IOException {
            s.setHeader("Cache-Control","no-store");
            Authentication auth=SecurityContextHolder.getContext().getAuthentication();
            if(authenticated(auth)) {
                Model.AdminAccount a=auth.getPrincipal() instanceof AuthService.Principal p?accounts.current(p):null;
                if(a==null) {
                    SecurityContextHolder.clearContext(); if(r.getSession(false)!=null) r.getSession(false).invalidate();
                    if(protectedPath(r)) { ApiProblem.write(s,401,"UNAUTHENTICATED"); return; }
                } else if(r.getServletPath().startsWith("/api/v1/admin/") && a.requiresPasswordChange) {
                    ApiProblem.write(s,403,"PASSWORD_CHANGE_REQUIRED"); return;
                } else if(r.getServletPath().startsWith("/api/v1/admin/")&&!"ADMIN".equals(a.role)) {
                    ApiProblem.write(s,403,"FORBIDDEN"); return;
                }
            }
            chain.doFilter(r,s);
        }
    }
}
