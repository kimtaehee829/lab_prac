package kr.ac.syu.hnv;

import jakarta.validation.constraints.*;
import java.util.List;
import kr.ac.syu.hnv.Model.*;

public final class Requests {
    private Requests() {}
    public record Login(@NotBlank @Size(max=32) String loginId,@NotBlank @Size(max=128) String password) {}
    public record Password(@NotBlank @Size(max=128) String currentPassword,@NotNull @Size(max=128) String newPassword) {}
    public record NewsInput(@NotBlank @Size(max=150) String title,@Size(max=300) String summary,
        @NotBlank String issueMonth,@NotNull Category category,@Size(max=50000) String bodyMarkdown,
        String coverImageId,@Size(max=20) List<String> bodyImageIds,@Size(max=100) List<String> memberIds,
        @Size(max=20) List<String> themeIds,@PositiveOrZero Long version) {}
    public record StatusInput(@NotNull Status status,@NotNull @PositiveOrZero Long version) {}
    public record MemberInput(@NotBlank @Size(max=100) String nameKo,@Size(max=100) String nameEn,
        @NotNull Role role,@NotNull Membership membershipStatus,@Size(max=5000) String bio,
        @Size(max=10) List<@NotBlank @Size(max=50) String> researchKeywords,String photoId,
        @Email @Size(max=254) String email,boolean showEmail,@Size(max=2048) String websiteUrl,
        @Size(max=2048) String linkedinUrl,@Size(max=2048) String googleScholarUrl,
        @Min(0) @Max(9999) int sortOrder,boolean isVisible,@PositiveOrZero Long version) {}
    public record ThemeInput(@NotBlank @Size(max=100) String title,@Size(max=300) String summary,
        @Size(max=20000) String descriptionMarkdown,String imageId,@Size(max=100) List<String> memberIds,
        @Min(0) @Max(9999) int sortOrder,boolean isVisible,@PositiveOrZero Long version) {}
    public record SiteInput(@NotBlank @Size(max=100) String labName,@NotBlank @Size(max=200) String affiliation,
        @NotBlank @Size(max=150) String headline,@NotBlank @Size(max=3000) String introduction,
        String heroImageId,@Size(max=300) String heroImageAlt,@Size(max=3) List<String> featuredThemeIds,
        @Size(max=3) List<String> featuredNewsIds,@NotNull @PositiveOrZero Long version) {}
    public record MediaInput(@Size(max=300) String altText,@Size(max=500) String sourceCredit,
        @NotNull @PositiveOrZero Long version) {}
}
