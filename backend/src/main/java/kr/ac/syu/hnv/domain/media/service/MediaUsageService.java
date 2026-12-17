package kr.ac.syu.hnv.domain.media.service;

import kr.ac.syu.hnv.domain.media.dto.MediaUsageResponse;
import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.member.repository.MemberRepository;
import kr.ac.syu.hnv.domain.news.repository.NewsRepository;
import kr.ac.syu.hnv.domain.site.entity.SiteSettings;
import kr.ac.syu.hnv.domain.site.repository.SiteSettingsRepository;
import kr.ac.syu.hnv.domain.theme.repository.ThemeRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** 이미지를 쓰는 곳을 찾는다. 숨김·임시 콘텐츠는 포함하고 삭제된 콘텐츠는 제외한다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MediaUsageService {

    private final SiteSettingsRepository siteSettingsRepository;
    private final NewsRepository newsRepository;
    private final MemberRepository memberRepository;
    private final ThemeRepository themeRepository;

    public List<MediaUsageResponse> findUsages(Media media) {
        List<MediaUsageResponse> usages = new ArrayList<>();
        SiteSettings site = siteSettingsRepository.getCurrent();
        if (site.getHeroImage() != null && site.getHeroImage().getId().equals(media.getId())) {
            usages.add(MediaUsageResponse.from(site));
        }
        newsRepository.findAllUsingImage(media.getId()).forEach(news -> usages.add(MediaUsageResponse.from(news)));
        memberRepository.findAllByDeletedAtIsNullAndPhotoId(media.getId())
                .forEach(member -> usages.add(MediaUsageResponse.from(member)));
        themeRepository.findAllByDeletedAtIsNullAndImageId(media.getId())
                .forEach(theme -> usages.add(MediaUsageResponse.from(theme)));
        return usages;
    }
}
