package kr.ac.syu.hnv.domain.attachment.service;

import kr.ac.syu.hnv.domain.attachment.dto.AttachmentResponse;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.attachment.repository.AttachmentRepository;
import kr.ac.syu.hnv.global.common.ContentFinder;
import kr.ac.syu.hnv.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;

@Service
@RequiredArgsConstructor
public class AttachmentService {
    private final AttachmentRepository repository;
    private final ContentFinder finder;
    private final Clock clock;

    @Transactional
    public AttachmentResponse register(String key, DocumentValidator.Validated document) {
        return AttachmentResponse.admin(repository.saveAndFlush(new Attachment(key, document.fileName(), document.contentType(), document.bytes().length, clock.instant())));
    }

    @Transactional(readOnly = true)
    public Attachment resolve(String id, boolean publicAccess) {
        Attachment attachment;
        try { attachment = finder.find(Attachment.class, id); }
        catch (CustomException e) { if (publicAccess) throw CustomException.notFound(); throw e; }
        if (publicAccess && repository.publishedNewsReferences(attachment.getId()) == 0
                && repository.visibleThemeReferences(attachment.getId()) == 0) throw CustomException.notFound();
        return attachment;
    }
}
