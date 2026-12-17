package kr.ac.syu.hnv.domain.site.entity;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.site.dto.SiteSettingsRequest;
import kr.ac.syu.hnv.domain.theme.entity.Theme;
import kr.ac.syu.hnv.global.common.Texts;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** 메인 화면 설정. 행은 마이그레이션이 만든 하나뿐이다. */
@Entity
@Getter
@Table(name = "site_settings")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SiteSettings {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Version
    private long version;

    @Column(nullable = false, length = 100)
    private String labName;

    @Column(nullable = false, length = 200)
    private String affiliation;

    @Column(nullable = false, length = 150)
    private String headline;

    @Column(nullable = false, length = 3000)
    private String introduction;

    @Column(nullable = false, length = 300)
    private String heroImageAlt = "";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hero_image_id")
    private Media heroImage;

    @ManyToMany
    @JoinTable(name = "site_theme",
            joinColumns = @JoinColumn(name = "site_id"), inverseJoinColumns = @JoinColumn(name = "theme_id"))
    @OrderColumn(name = "position")
    private List<Theme> featuredThemes = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "site_news",
            joinColumns = @JoinColumn(name = "site_id"), inverseJoinColumns = @JoinColumn(name = "news_id"))
    @OrderColumn(name = "position")
    private List<News> featuredNews = new ArrayList<>();

    private Instant updatedAt = Instant.now();

    public void update(SiteSettingsRequest request, Media heroImage, List<Theme> featuredThemes,
                       List<News> featuredNews, Instant now) {
        labName = request.labName();
        affiliation = request.affiliation();
        headline = request.headline();
        introduction = request.introduction();
        heroImageAlt = Texts.orEmpty(request.heroImageAlt());
        this.heroImage = heroImage;
        this.featuredThemes.clear();
        this.featuredThemes.addAll(featuredThemes);
        this.featuredNews.clear();
        this.featuredNews.addAll(featuredNews);
        updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
    }
}
