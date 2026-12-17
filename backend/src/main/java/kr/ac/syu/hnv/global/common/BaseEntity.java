package kr.ac.syu.hnv.global.common;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import lombok.Getter;

import java.time.Instant;

/** 관리자가 편집하는 콘텐츠의 공통 필드. 삭제는 논리 삭제이며 version으로 동시 수정을 막는다. */
@Getter
@MappedSuperclass
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    private Instant createdAt = Instant.now();

    private Instant updatedAt = Instant.now();

    private Instant deletedAt;

    public boolean isLive() {
        return deletedAt == null;
    }

    /** 연결 항목만 바뀐 수정에서도 version이 오르도록 updatedAt을 항상 증가시킨다. */
    public void touch(Instant now) {
        updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
    }

    public void markDeleted(Instant now) {
        deletedAt = now;
        touch(now);
    }

    public void requireVersion(Long supplied) {
        Versions.require(version, supplied);
    }

    protected void initializeTimestamps(Instant now) {
        createdAt = now;
        updatedAt = now;
    }
}
