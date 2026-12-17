package kr.ac.syu.hnv.domain.news.entity;

public enum NewsStatus {

    DRAFT, PUBLISHED, HIDDEN;

    /** 임시 저장 → 공개, 공개 ↔ 숨김만 허용한다. 같은 상태로의 요청은 그대로 통과한다. */
    public boolean canChangeTo(NewsStatus target) {
        return this == target || target == PUBLISHED || (this == PUBLISHED && target == HIDDEN);
    }
}
