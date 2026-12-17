package kr.ac.syu.hnv.domain.site.repository;

import kr.ac.syu.hnv.domain.site.entity.SiteSettings;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SiteSettingsRepository extends JpaRepository<SiteSettings, Long> {

    default SiteSettings getCurrent() {
        return findById(SiteSettings.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Site settings row is missing."));
    }
}
