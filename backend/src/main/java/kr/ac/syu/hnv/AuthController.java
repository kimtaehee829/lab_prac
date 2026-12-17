package kr.ac.syu.hnv;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    final AuthService service; final HttpSessionSecurityContextRepository contexts; final HttpSessionCsrfTokenRepository tokens; final Environment env;
    AuthController(AuthService service,HttpSessionSecurityContextRepository contexts,HttpSessionCsrfTokenRepository tokens,Environment env) {
        this.service=service; this.contexts=contexts; this.tokens=tokens; this.env=env;
    }
    @GetMapping("/csrf") Object csrf(CsrfToken token) { return ContentService.map("token",token.getToken(),"headerName",token.getHeaderName()); }
    @PostMapping("/login") Object login(@RequestBody @Valid Requests.Login input,HttpServletRequest request,HttpServletResponse response) {
        AuthService.Outcome result=service.authenticate(input.loginId(),input.password(),request.getRemoteAddr());
        if(result.error()!=null) throw new ApiProblem(result.status(),result.error(),result.error().equals("RATE_LIMITED")?"Too many attempts. Try again later.":"Login failed.");
        var a=result.account();
        request.getSession(true); request.changeSessionId();
        var principal=new AuthService.Principal(a.id,a.loginId,a.credentialVersion);
        var auth=UsernamePasswordAuthenticationToken.authenticated(principal,null,List.of(new SimpleGrantedAuthority("ROLE_"+a.role)));
        var context=SecurityContextHolder.createEmptyContext(); context.setAuthentication(auth); SecurityContextHolder.setContext(context);
        contexts.saveContext(context,request,response); tokens.saveToken(null,request,response);
        return service.dto(a);
    }
    @GetMapping("/me") Object me(Authentication auth) {
        var a=service.current((AuthService.Principal)auth.getPrincipal());
        if(a==null) throw new ApiProblem(401,"UNAUTHENTICATED","Authentication is required."); return service.dto(a);
    }
    @PutMapping("/password") ResponseEntity<Void> password(Authentication auth,@RequestBody @Valid Requests.Password input,HttpServletRequest r,HttpServletResponse s) {
        var result=service.change((AuthService.Principal)auth.getPrincipal(),input.currentPassword(),input.newPassword(),r.getRemoteAddr());
        if(result.error()!=null) throw new ApiProblem(result.status(),result.error(),"Password change could not be completed.");
        clear(r,s); return ResponseEntity.noContent().build();
    }
    @PostMapping("/logout") ResponseEntity<Void> logout(HttpServletRequest r,HttpServletResponse s) { clear(r,s); return ResponseEntity.noContent().build(); }
    void clear(HttpServletRequest r,HttpServletResponse s) {
        SecurityContextHolder.clearContext(); if(r.getSession(false)!=null) r.getSession(false).invalidate();
        String name=env.getProperty("server.servlet.session.cookie.name","__Host-HNVSESSION");
        s.addHeader("Set-Cookie",ResponseCookie.from(name,"").path("/").httpOnly(true).secure(env.getProperty("server.servlet.session.cookie.secure",Boolean.class,true)).sameSite("Lax").maxAge(0).build().toString());
    }
}

@Configuration
class BootstrapConfig {
    @Bean @ConditionalOnProperty(name="hnv.bootstrap-admin",havingValue="true")
    ApplicationRunner bootstrap(AuthService service) { return args->{
        boolean created=service.bootstrap();
        System.out.println(created?"Initial administrator created; password change is required before publication.":"Administrator already exists; no credentials were changed.");
    }; }
}
