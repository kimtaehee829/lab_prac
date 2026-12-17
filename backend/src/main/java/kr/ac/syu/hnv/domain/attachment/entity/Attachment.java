package kr.ac.syu.hnv.domain.attachment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import kr.ac.syu.hnv.global.common.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Attachment extends BaseEntity {
    @Column(nullable = false, unique = true, length = 100)
    private String storageKey;
    @Column(nullable = false, length = 255)
    private String fileName;
    @Column(nullable = false, length = 150)
    private String contentType;
    private long sizeBytes;

    public Attachment(String storageKey, String fileName, String contentType, long sizeBytes, Instant now) {
        this.storageKey = storageKey;
        this.fileName = fileName;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        initializeTimestamps(now);
    }
}
