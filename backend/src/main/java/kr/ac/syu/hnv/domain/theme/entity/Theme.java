package kr.ac.syu.hnv.domain.theme.entity;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.theme.dto.ThemeRequest;
import kr.ac.syu.hnv.global.common.BaseEntity;
import kr.ac.syu.hnv.global.common.Texts;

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id")
    private Media image;

    @ManyToMany
    @JoinTable(name = "theme_member",
            joinColumns = @JoinColumn(name = "theme_id"), inverseJoinColumns = @JoinColumn(name = "member_id"))
    @OrderColumn(name = "position")
    private List<Member> members = new ArrayList<>();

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
        this.image = image;
        this.members.clear();
        this.members.addAll(members);
        sortOrder = request.sortOrder();
        isVisible = request.isVisible();
    }

    /** 방문자에게 보여도 되는지. */
    public boolean isPublic() {
        return isLive() && isVisible;
    }
}
