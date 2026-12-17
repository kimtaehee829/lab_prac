package kr.ac.syu.hnv.domain.theme.repository;

import kr.ac.syu.hnv.domain.theme.entity.Theme;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ThemeRepository extends JpaRepository<Theme, Long> {

    List<Theme> findAllByDeletedAtIsNull();

    List<Theme> findAllByDeletedAtIsNullAndImageId(Long imageId);
}
