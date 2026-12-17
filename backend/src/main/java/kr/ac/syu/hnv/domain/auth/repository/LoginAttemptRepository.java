package kr.ac.syu.hnv.domain.auth.repository;

import kr.ac.syu.hnv.domain.auth.entity.LoginAttempt;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, String> {

    @Query("select count(a) from LoginAttempt a where a.bucketKey <> 'mutex'")
    long countBuckets();

    @Query("""
            select a.bucketKey from LoginAttempt a
            where a.bucketKey <> 'mutex' and a.windowStart < :cutoff
              and (a.blockedUntil is null or a.blockedUntil <= :now)
            order by a.windowStart""")
    List<String> findExpiredKeys(@Param("cutoff") Instant cutoff, @Param("now") Instant now, Limit limit);

    @Query("""
            select a.bucketKey from LoginAttempt a
            where a.bucketKey <> 'mutex' and a.bucketKey <> :keyInUse
              and (a.blockedUntil is null or a.blockedUntil <= :now)
            order by a.failures, a.windowStart""")
    List<String> findEvictableKeys(@Param("keyInUse") String keyInUse, @Param("now") Instant now, Limit limit);

    @Modifying
    @Query("delete from LoginAttempt a where a.bucketKey in :keys")
    int deleteByKeys(@Param("keys") List<String> keys);
}
