package kr.ac.syu.hnv;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import jakarta.persistence.LockModeType;
import kr.ac.syu.hnv.Model.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

@Service
@Transactional
public class AuthService {
    static final long MAX_BUCKETS=10_000;
    public record Principal(long id,String loginId,long credentialVersion) implements Serializable,java.security.Principal {
        @Override public String getName() { return loginId; }
    }
    public record Outcome(AdminAccount account,String error,int status) {}
    final Store db; final Clock clock; final PasswordEncoder encoder; final String dummyHash;
    AuthService(Store db,Clock clock,PasswordEncoder encoder) {
        this.db=db; this.clock=clock; this.encoder=encoder; dummyHash=encoder.encode(UUID.randomUUID().toString());
    }
    public Map<String,Object> dto(AdminAccount a) {
        return ContentService.map("id",a.id.toString(),"loginId",a.loginId,"role",a.role,"requiresPasswordChange",a.requiresPasswordChange);
    }
    public AdminAccount current(Principal p) {
        AdminAccount a=db.find(AdminAccount.class,p.id());
        return a!=null&&a.active&&a.credentialVersion==p.credentialVersion()?a:null;
    }
    void mutex() { db.em().find(LoginBucket.class,"mutex",LockModeType.PESSIMISTIC_WRITE); }
    String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch(Exception e) { throw new IllegalStateException(e); }
    }
    LoginBucket bucket(String key) { return bucket(key,key); }
    LoginBucket bucket(String key,String inUse) {
        LoginBucket b=db.em().find(LoginBucket.class,key); Instant now=clock.instant();
        if(b==null) {
            if(bucketCount()>=MAX_BUCKETS) {
                if(expireLocked()==0) evictLocked(inUse);
                // Only active blocks remain: refuse rather than release one.
                if(bucketCount()>=MAX_BUCKETS) return null;
            }
            b=new LoginBucket(); b.bucketKey=key; b.windowStart=now; db.save(b);
        }
        if(b.blockedUntil!=null&&now.isBefore(b.blockedUntil)) return b;
        if(b.windowStart==null||b.blockedUntil!=null||!now.isBefore(b.windowStart.plusSeconds(900))) {
            b.windowStart=now; b.failures=0; b.blockedUntil=null;
        }
        return b;
    }
    long bucketCount() { return db.em().createQuery("select count(b) from LoginBucket b where b.bucketKey<>'mutex'",Long.class).getSingleResult(); }
    int expireLocked() {
        Instant now=clock.instant();
        var expired=db.em().createQuery("select b.bucketKey from LoginBucket b where b.bucketKey<>'mutex' and b.windowStart<:cutoff and (b.blockedUntil is null or b.blockedUntil<=:now) order by b.windowStart",String.class)
            .setParameter("cutoff",now.minusSeconds(1800)).setParameter("now",now).setMaxResults(500).getResultList();
        if(expired.isEmpty()) return 0;
        return db.em().createQuery("delete from LoginBucket b where b.bucketKey in :keys").setParameter("keys",expired).executeUpdate();
    }
    /** A full table must not lock out every new address, so drop the least suspicious counters but never an active block. */
    int evictLocked(String inUse) {
        var keys=db.em().createQuery("select b.bucketKey from LoginBucket b where b.bucketKey<>'mutex' and b.bucketKey<>:inUse and (b.blockedUntil is null or b.blockedUntil<=:now) order by b.failures,b.windowStart",String.class)
            .setParameter("inUse",inUse).setParameter("now",clock.instant()).setMaxResults(500).getResultList();
        if(keys.isEmpty()) return 0;
        return db.em().createQuery("delete from LoginBucket b where b.bucketKey in :keys").setParameter("keys",keys).executeUpdate();
    }
    @Scheduled(fixedDelayString="${hnv.auth.cleanup-delay-ms:300000}",initialDelay=300000)
    public int expireBuckets() { mutex(); return expireLocked(); }
    boolean blocked(LoginBucket b) { return b==null||(b.blockedUntil!=null&&clock.instant().isBefore(b.blockedUntil)); }
    void failure(LoginBucket b,int limit) { if(++b.failures>=limit) b.blockedUntil=clock.instant().plusSeconds(900); }
    public Outcome authenticate(String login,String password,String ip) {
        mutex(); var address=bucket(hash("ip:"+ip));
        if(blocked(address)) return new Outcome(null,"RATE_LIMITED",429);
        var pair=bucket(hash("pair:"+login.toLowerCase(Locale.ROOT)+":"+ip),address.bucketKey);
        if(blocked(pair)) return new Outcome(null,"RATE_LIMITED",429);
        AdminAccount a=db.account(login);
        if(a!=null) db.em().lock(a,LockModeType.PESSIMISTIC_WRITE);
        boolean matches=password.getBytes(StandardCharsets.UTF_8).length<=72&&encoder.matches(password,a==null?dummyHash:a.passwordHash);
        if(!matches||a==null||!a.active||!"ADMIN".equals(a.role)) {
            failure(pair,5); failure(address,30); return new Outcome(null,"LOGIN_FAILED",401);
        }
        pair.failures=0; pair.blockedUntil=null; pair.windowStart=clock.instant();
        return new Outcome(a,null,200);
    }
    public Outcome change(Principal principal,String current,String replacement,String ip) {
        mutex(); var address=bucket(hash("ip:"+ip));
        if(blocked(address)) return new Outcome(null,"RATE_LIMITED",429);
        var pair=bucket(hash("pair:"+principal.loginId().toLowerCase(Locale.ROOT)+":"+ip),address.bucketKey);
        if(blocked(pair)) return new Outcome(null,"RATE_LIMITED",429);
        AdminAccount a=db.lock(AdminAccount.class,principal.id());
        if(a==null||!a.active||a.credentialVersion!=principal.credentialVersion()) return new Outcome(null,"UNAUTHENTICATED",401);
        if(current.getBytes(StandardCharsets.UTF_8).length>72||!encoder.matches(current,a.passwordHash)) {
            failure(pair,5); failure(address,30); return new Outcome(null,"CURRENT_PASSWORD_INVALID",400);
        }
        int count=replacement.codePointCount(0,replacement.length());
        if(replacement.isBlank()||count<8||count>64||replacement.getBytes(StandardCharsets.UTF_8).length>72||replacement.equals("0000")||encoder.matches(replacement,a.passwordHash))
            return new Outcome(null,"PASSWORD_POLICY_VIOLATION",400);
        a.passwordHash=encoder.encode(replacement); a.requiresPasswordChange=false;
        a.passwordChangedAt=clock.instant(); a.credentialVersion++;
        pair.failures=0; pair.blockedUntil=null; db.flush(); return new Outcome(a,null,204);
    }
    public boolean bootstrap() {
        // Schema mutex also serializes explicit bootstrap commands on multiple instances.
        mutex(); if(db.account("admin")!=null) return false;
        AdminAccount a=new AdminAccount(); a.loginId="admin"; a.passwordHash=encoder.encode("0000"); db.save(a); db.flush(); return true;
    }
}
