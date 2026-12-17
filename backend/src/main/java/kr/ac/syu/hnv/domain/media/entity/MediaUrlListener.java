package kr.ac.syu.hnv.domain.media.entity;

import kr.ac.syu.hnv.domain.media.storage.ImageStorage;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Builds each image address from the current storage, so changing storage needs no data rewrite. */
@Component
@RequiredArgsConstructor
public class MediaUrlListener {

    private final ImageStorage imageStorage;

    @PostLoad
    @PostPersist
    void resolve(Media media) {
        media.resolveUrl(imageStorage.url(media.getStorageKey()));
    }
}
