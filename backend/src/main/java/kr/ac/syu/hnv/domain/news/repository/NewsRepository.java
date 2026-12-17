package kr.ac.syu.hnv.domain.news.repository;

import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.news.entity.NewsStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NewsRepository extends JpaRepository<News, Long> {

    List<News> findAllByDeletedAtIsNull();

    List<News> findAllByDeletedAtIsNullAndStatus(NewsStatus status);

    @Query("""
            select distinct n from News n left join n.bodyImages image
            where n.deletedAt is null and (n.coverImage.id = :mediaId or image.id = :mediaId)""")
    List<News> findAllUsingImage(@Param("mediaId") Long mediaId);

    /** 방문자에게 보이는 글, 최신순. */
    default List<News> findAllPublished() {
        return findAllByDeletedAtIsNullAndStatus(NewsStatus.PUBLISHED).stream().sorted(News.LATEST_FIRST).toList();
    }
}
