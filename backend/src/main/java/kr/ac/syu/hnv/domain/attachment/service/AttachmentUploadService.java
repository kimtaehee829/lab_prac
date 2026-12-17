package kr.ac.syu.hnv.domain.attachment.service;

import kr.ac.syu.hnv.domain.attachment.dto.AttachmentResponse;
import kr.ac.syu.hnv.domain.attachment.storage.AttachmentStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

/** Storage I/O is outside metadata transactions. Unreferenced uploads are retained. */
@Service
@RequiredArgsConstructor
public class AttachmentUploadService {
    private final DocumentValidator validator;
    private final AttachmentStorage storage;
    private final AttachmentService attachments;
    public AttachmentResponse upload(MultipartFile file) {
        var document = validator.validate(file);
        String key = UUID.randomUUID() + "." + document.extension();
        storage.put(key, document.bytes(), document.contentType());
        return attachments.register(key, document);
    }
}
