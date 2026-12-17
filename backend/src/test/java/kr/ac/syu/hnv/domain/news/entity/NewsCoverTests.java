package kr.ac.syu.hnv.domain.news.entity;

import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.news.dto.NewsRequest;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class NewsCoverTests {
    @Test void fallbackSkipsDeletedImagesAndNeverChangesSourceRelationships() {
        var now = Instant.now();
        Media deleted = Media.builder().now(now).build();
        deleted.markDeleted(now);
        Media first = Media.builder().now(now).build();
        Media second = Media.builder().now(now).build();
        var request = new NewsRequest("Title", "Summary", "2026-01", NewsCategory.RESEARCH,
                "Body", null, null, List.of(), List.of(), List.of(), null, null);
        var news = News.create(request, new NewsReferences(null, List.of(deleted, second, first), List.of(), List.of()), null, now);
        assertThat(news.getEffectiveCoverImage()).isSameAs(second);
        assertThat(news.getCoverImage()).isNull();
        assertThat(news.getBodyImages()).containsExactly(deleted, second, first);
        news.update(request, new NewsReferences(first, List.of(second), List.of(), List.of()), null);
        assertThat(news.getEffectiveCoverImage()).isSameAs(first);
        news.update(request, new NewsReferences(null, List.of(deleted), List.of(), List.of()), null);
        assertThat(news.getEffectiveCoverImage()).isNull();
    }
}
