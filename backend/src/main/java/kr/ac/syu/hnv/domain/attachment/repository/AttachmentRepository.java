package kr.ac.syu.hnv.domain.attachment.repository;

import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {
    @Query(value = "SELECT COUNT(*) FROM news_attachment na JOIN news n ON n.id=na.news_id "
            + "WHERE na.attachment_id=:id AND n.deleted_at IS NULL AND n.status='PUBLISHED'", nativeQuery = true)
    long publishedNewsReferences(@Param("id") long id);
    @Query(value = "SELECT COUNT(*) FROM theme_attachment ta JOIN research_theme t ON t.id=ta.theme_id "
            + "WHERE ta.attachment_id=:id AND t.deleted_at IS NULL AND t.is_visible=TRUE", nativeQuery = true)
    long visibleThemeReferences(@Param("id") long id);
}
