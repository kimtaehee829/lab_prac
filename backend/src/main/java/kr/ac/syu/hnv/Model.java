package kr.ac.syu.hnv;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Persistence models are never sent directly to clients. */
public final class Model {
    private Model() {}
    public enum Status { DRAFT, PUBLISHED, HIDDEN }
    public enum Category { RESEARCH, PUBLICATION, AWARD, PEOPLE, EVENT, NOTICE }
    public enum Role { PROFESSOR, POSTDOC, PHD, MS, INTEGRATED, UNDERGRADUATE }
    public enum Membership { CURRENT, ALUMNI }

    @MappedSuperclass
    public abstract static class Content {
        @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
        @Version public long version;
        public Instant createdAt = Instant.now();
        public Instant updatedAt = Instant.now();
        public Instant deletedAt;
    }
    @Entity(name="AdminAccount") @Table(name="admin_account")
    public static class AdminAccount {
        @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
        @Column(nullable=false,unique=true,length=32) public String loginId;
        @Column(nullable=false,length=100) public String passwordHash;
        @Column(nullable=false,length=20) public String role="ADMIN";
        public boolean active=true;
        public boolean requiresPasswordChange=true;
        public Instant passwordChangedAt;
        public long credentialVersion;
        @Version public long version;
    }
    @Entity(name="Media") @Table(name="media")
    public static class Media extends Content {
        @Column(nullable=false,unique=true,length=100) public String storageKey;
        @Column(nullable=false,length=2048) public String url;
        @Column(nullable=false,length=50) public String contentType;
        public long sizeBytes;
        public int width;
        public int height;
        @Column(nullable=false,length=300) public String altText="";
        @Column(length=500) public String sourceCredit;
        @ManyToOne(fetch=FetchType.LAZY) public AdminAccount uploadedBy;
    }
    @Entity(name="Member") @Table(name="member")
    public static class Member extends Content {
        @Column(nullable=false,length=100) public String nameKo;
        @Column(length=100) public String nameEn="";
        @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) public Role role;
        @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) public Membership membershipStatus;
        @Column(nullable=false,length=5000) public String bio="";
        @ElementCollection @CollectionTable(name="member_keyword",joinColumns=@JoinColumn(name="member_id"))
        @Column(name="keyword",length=50) @OrderColumn(name="position") public List<String> researchKeywords=new ArrayList<>();
        @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="photo_id") public Media photo;
        @Column(length=254) public String email;
        public boolean showEmail;
        @Column(length=2048) public String websiteUrl;
        @Column(length=2048) public String linkedinUrl;
        @Column(length=2048) public String googleScholarUrl;
        public int sortOrder;
        public boolean isVisible;
    }
    @Entity(name="Theme") @Table(name="research_theme")
    public static class Theme extends Content {
        @Column(nullable=false,length=100) public String title;
        @Column(nullable=false,length=300) public String summary="";
        @Column(nullable=false,columnDefinition="MEDIUMTEXT") public String descriptionMarkdown="";
        @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="image_id") public Media image;
        @ManyToMany @JoinTable(name="theme_member",joinColumns=@JoinColumn(name="theme_id"),inverseJoinColumns=@JoinColumn(name="member_id"))
        @OrderColumn(name="position") public List<Member> members=new ArrayList<>();
        public int sortOrder;
        public boolean isVisible;
    }
    @Entity(name="News") @Table(name="news")
    public static class News extends Content {
        @Column(nullable=false,length=150) public String title;
        @Column(nullable=false,length=300) public String summary="";
        @Column(nullable=false,length=7) public String issueMonth;
        @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) public Category category;
        @Column(nullable=false,columnDefinition="MEDIUMTEXT") public String bodyMarkdown="";
        @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) public Status status=Status.DRAFT;
        public Instant publishedAt;
        @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="cover_image_id") public Media coverImage;
        @ManyToMany @JoinTable(name="news_image",joinColumns=@JoinColumn(name="news_id"),inverseJoinColumns=@JoinColumn(name="media_id"))
        @OrderColumn(name="position") public List<Media> bodyImages=new ArrayList<>();
        @ManyToMany @JoinTable(name="news_member",joinColumns=@JoinColumn(name="news_id"),inverseJoinColumns=@JoinColumn(name="member_id"))
        @OrderColumn(name="position") public List<Member> members=new ArrayList<>();
        @ManyToMany @JoinTable(name="news_theme",joinColumns=@JoinColumn(name="news_id"),inverseJoinColumns=@JoinColumn(name="theme_id"))
        @OrderColumn(name="position") public List<Theme> themes=new ArrayList<>();
        @ManyToOne(fetch=FetchType.LAZY) public AdminAccount createdBy;
        @ManyToOne(fetch=FetchType.LAZY) public AdminAccount updatedBy;
    }
    @Entity(name="SiteSettings") @Table(name="site_settings")
    public static class SiteSettings {
        @Id public Long id=1L;
        @Version public long version;
        @Column(nullable=false,length=100) public String labName;
        @Column(nullable=false,length=200) public String affiliation;
        @Column(nullable=false,length=150) public String headline;
        @Column(nullable=false,length=3000) public String introduction;
        @Column(nullable=false,length=300) public String heroImageAlt="";
        @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="hero_image_id") public Media heroImage;
        @ManyToMany @JoinTable(name="site_theme",joinColumns=@JoinColumn(name="site_id"),inverseJoinColumns=@JoinColumn(name="theme_id"))
        @OrderColumn(name="position") public List<Theme> featuredThemes=new ArrayList<>();
        @ManyToMany @JoinTable(name="site_news",joinColumns=@JoinColumn(name="site_id"),inverseJoinColumns=@JoinColumn(name="news_id"))
        @OrderColumn(name="position") public List<News> featuredNews=new ArrayList<>();
        public Instant updatedAt=Instant.now();
    }
    @Entity(name="LoginBucket") @Table(name="login_attempt")
    public static class LoginBucket {
        @Id @Column(length=64) public String bucketKey;
        public Instant windowStart;
        public int failures;
        public Instant blockedUntil;
    }
    @Entity(name="StorageTask") @Table(name="storage_task")
    public static class StorageTask {
        @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
        @Column(nullable=false,length=100) public String storageKey;
        public int attempts;
        public Instant nextAttempt=Instant.now();
        public Instant createdAt=Instant.now();
        public Instant cleanupStartedAt;
        @Column(length=36) public String claimToken;
        public Instant claimUntil;
    }
}
