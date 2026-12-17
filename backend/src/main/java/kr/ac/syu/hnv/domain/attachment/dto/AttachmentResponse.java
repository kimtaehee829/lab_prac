package kr.ac.syu.hnv.domain.attachment.dto;

import kr.ac.syu.hnv.domain.attachment.entity.Attachment;

public record AttachmentResponse(String id, String fileName, long sizeBytes, String contentType,
                                 String downloadUrl, long version) {
    public static AttachmentResponse admin(Attachment attachment) { return from(attachment, "admin"); }
    public static AttachmentResponse publicFile(Attachment attachment) { return from(attachment, "public"); }
    private static AttachmentResponse from(Attachment attachment, String audience) {
        return new AttachmentResponse(attachment.getId().toString(), attachment.getFileName(), attachment.getSizeBytes(),
                attachment.getContentType(), "/api/v1/" + audience + "/attachments/" + attachment.getId() + "/download", attachment.getVersion());
    }
}
