package kr.ac.syu.hnv.domain.theme.entity;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.attachment.entity.Attachment;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.theme.dto.ThemeRequest;
import kr.ac.syu.hnv.global.common.BaseEntity;
import kr.ac.syu.hnv.global.common.Texts;
import kr.ac.syu.hnv.global.common.RichText;
import kr.ac.syu.hnv.global.exception.CustomException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

@Entity
@Getter
@Table(name = "research_theme")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Theme extends BaseEntity {

    public static final Comparator<Theme> DISPLAY_ORDER = Comparator.comparingInt(Theme::getSortOrder)
            .thenComparing(Theme::getId);

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 300)
    private String summary = "";

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String descriptionMarkdown = "";

    @Column(columnDefinition = "MEDIUMTEXT")
    private String descriptionHtml;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id")
    private Media image;

    @ManyToMany
    @JoinTable(name = "theme_member",
            joinColumns = @JoinColumn(name = "theme_id"), inverseJoinColumns = @JoinColumn(name = "member_id"))
    @OrderColumn(name = "position")
    private List<Member> members = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "theme_attachment", joinColumns = @JoinColumn(name = "theme_id"), inverseJoinColumns = @JoinColumn(name = "attachment_id"))
    @OrderColumn(name = "position")
    private List<Attachment> attachments = new ArrayList<>();

    public void replaceAttachments(List<Attachment> next) {
        attachments.clear(); attachments.addAll(next);
    }

    private int sortOrder;

    private boolean isVisible;

    public static Theme create(ThemeRequest request, Media image, List<Member> members, Instant now) {
        Theme theme = new Theme();
        theme.initializeTimestamps(now);
        theme.update(request, image, members);
        return theme;
    }

    public void update(ThemeRequest request, Media image, List<Member> members) {
        title = request.title();
        summary = Texts.orEmpty(request.summary());
        descriptionMarkdown = Texts.orEmpty(request.descriptionMarkdown());
        descriptionHtml = RichText.sanitize(request.descriptionHtml(), 20000);
        this.image = image;
        this.members.clear();
        this.members.addAll(members);
        if (request.sortOrder() != null) sortOrder = request.sortOrder();
        isVisible = request.isVisible();
        if (isVisible && (Texts.isBlank(summary) || !RichText.hasMeaningfulText(descriptionHtml, descriptionMarkdown))) {
            throw CustomException.invalid("A visible theme requires summary and meaningful description text (HTML or Markdown).");
        }
    }

    public void reorder(int position) {
        sortOrder = position;
    }

    /** 방문자에게 보여도 되는지. */
    public boolean isPublic() {
        return isLive() && isVisible;
    }
}
