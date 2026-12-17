package kr.ac.syu.hnv.domain.site.dto;

import kr.ac.syu.hnv.domain.media.dto.MediaResponse;
import kr.ac.syu.hnv.domain.site.entity.SiteSettings;

/** 방문자용 연구실 소개. 연락처·주소·연구원 정보는 넣지 않는다. */
public record SiteResponse(String labName, String affiliation, String headline, String introduction,
                           MediaResponse heroImage, String heroImageAlt, long version) {

    public static SiteResponse from(SiteSettings site) {
        return new SiteResponse(site.getLabName(), site.getAffiliation(), site.getHeadline(), site.getIntroduction(),
                MediaResponse.from(site.getHeroImage()), site.getHeroImageAlt(), site.getVersion());
    }
}
