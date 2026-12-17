package kr.ac.syu.hnv.domain.media.entity;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;
import kr.ac.syu.hnv.global.common.BaseEntity;
import kr.ac.syu.hnv.global.common.Texts;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@Table(name = "media")
@EntityListeners(MediaUrlListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Media extends BaseEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String storageKey;

    /** Built from the storage key whenever the entity is loaded or saved; never stored. */
    @Transient
    private String url;

    @Column(nullable = false, length = 50)
    private String contentType;

    private long sizeBytes;

    private int width;

    private int height;

    @Column(nullable = false, length = 300)
    private String altText = "";

    @Column(length = 500)
    private String sourceCredit;

    @ManyToOne(fetch = FetchType.LAZY)
    private AdminAccount uploadedBy;

    @Builder
    private Media(String storageKey, String contentType, long sizeBytes, int width, int height,
                  String altText, String sourceCredit, AdminAccount uploadedBy, Instant now) {
        this.storageKey = storageKey;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.width = width;
        this.height = height;
        this.altText = Texts.orEmpty(altText);
        this.sourceCredit = sourceCredit;
        this.uploadedBy = uploadedBy;
        initializeTimestamps(now);
    }

    void resolveUrl(String url) {
        this.url = url;
    }

    public void describe(String altText, String sourceCredit, Instant now) {
        this.altText = Texts.orEmpty(altText);
        this.sourceCredit = sourceCredit;
        touch(now);
    }
}
