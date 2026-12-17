package kr.ac.syu.hnv.domain.news.entity;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.news.dto.NewsRequest;
import kr.ac.syu.hnv.domain.theme.entity.Theme;
import kr.ac.syu.hnv.global.common.BaseEntity;
import kr.ac.syu.hnv.global.common.Texts;
import kr.ac.syu.hnv.global.common.RichText;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Entity
@Getter
@Table(name = "news")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class News extends BaseEntity {

    /** 최초 발행 시각의 최신순. 발행하지 않은 글은 뒤에 둔다. */
    public static final Comparator<News> LATEST_FIRST = Comparator
            .comparing(News::getPublishedAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(News::getId, Comparator.reverseOrder());

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 300)
    private String summary = "";

    @Column(nullable = false, length = 7)
    private String issueMonth;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NewsCategory category;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String bodyMarkdown = "";

    @Column(columnDefinition = "MEDIUMTEXT")
    private String bodyHtml;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NewsStatus status = NewsStatus.DRAFT;

    private Instant publishedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cover_image_id")
    private Media coverImage;

    @ManyToMany
    @JoinTable(name = "news_image",
            joinColumns = @JoinColumn(name = "news_id"), inverseJoinColumns = @JoinColumn(name = "media_id"))
    @OrderColumn(name = "position")
    private List<Media> bodyImages = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "news_member",
            joinColumns = @JoinColumn(name = "news_id"), inverseJoinColumns = @JoinColumn(name = "member_id"))
    @OrderColumn(name = "position")
    private List<Member> members = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "news_theme",
            joinColumns = @JoinColumn(name = "news_id"), inverseJoinColumns = @JoinColumn(name = "theme_id"))
    @OrderColumn(name = "position")
    private List<Theme> themes = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "news_attachment", joinColumns = @JoinColumn(name = "news_id"), inverseJoinColumns = @JoinColumn(name = "attachment_id"))
    @OrderColumn(name = "position")
    private List<Attachment> attachments = new ArrayList<>();

    public void replaceAttachments(List<Attachment> next) { replace(attachments, next); }

    @ManyToOne(fetch = FetchType.LAZY)
    private AdminAccount createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    private AdminAccount updatedBy;

    public static News create(NewsRequest request, NewsReferences references, AdminAccount author, Instant now) {
        News news = new News();
        news.initializeTimestamps(now);
        news.createdBy = author;
        news.update(request, references, author);
        return news;
    }

    /** 공개 중인 글은 수정 결과도 공개 조건을 만족해야 한다. */
    public void update(NewsRequest request, NewsReferences references, AdminAccount editor) {
        title = request.title();
        summary = Texts.orEmpty(request.summary());
        issueMonth = request.issueMonth();
        category = request.category();
        bodyMarkdown = Texts.orEmpty(request.bodyMarkdown());
        bodyHtml = RichText.sanitize(request.bodyHtml(), 50000, references.managedImageIds());
        coverImage = references.coverImage();
        replace(bodyImages, references.bodyImages());
        replace(members, references.members());
        replace(themes, references.themes());
        updatedBy = editor;
        if (status == NewsStatus.PUBLISHED) {
            requirePublishable();
        }
    }

    /** 숨겼다가 다시 공개해도 최초 발행 시각은 유지한다. */
    public void changeStatus(NewsStatus target, AdminAccount editor, Instant now) {
        if (!status.canChangeTo(target)) {
            throw new CustomException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Allowed transitions are draft to published and published to/from hidden.");
        }
        if (target == NewsStatus.PUBLISHED) {
            requirePublishable();
            if (publishedAt == null) {
                publishedAt = now;
            }
        }
        status = target;
        updatedBy = editor;
    }

    /** 방문자에게 보여도 되는지. */
    public boolean isPublic() {
        return isLive() && status == NewsStatus.PUBLISHED;
    }

    /** Body HTML with the current address of each image; the stored HTML keeps only media ids. */
    public String getRenderedBodyHtml() {
        Map<String, String> urls = bodyImages.stream().filter(Media::isLive)
                .collect(Collectors.toMap(media -> media.getId().toString(), Media::getUrl, (a, b) -> a));
        return RichText.withImageUrls(bodyHtml, urls);
    }

    public Media getEffectiveCoverImage() {
        if (coverImage != null && coverImage.isLive()) return coverImage;
        return bodyImages.stream().filter(Media::isLive).findFirst().orElse(null);
    }

    private void requirePublishable() {
        if (Texts.isBlank(summary) || !RichText.hasMeaningfulText(bodyHtml, bodyMarkdown)) {
            throw CustomException.invalid("Publishing requires summary and meaningful body text (HTML or Markdown).");
        }
    }

    private static <T> void replace(List<T> current, List<T> next) {
        current.clear();
        current.addAll(next);
    }
}
