package kr.ac.syu.hnv.domain.media.repository;

import kr.ac.syu.hnv.domain.media.entity.Media;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MediaRepository extends JpaRepository<Media, Long> {

    List<Media> findAllByDeletedAtIsNullOrderByIdDesc();
}
