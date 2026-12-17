package kr.ac.syu.hnv.global.common;

import java.util.List;

/** 편집 화면용 연결 ID 목록. 삭제된 항목을 빼야 그대로 다시 저장할 수 있다. */
public final class LiveIds {

    private LiveIds() {
    }

    public static List<String> of(List<? extends BaseEntity> entities) {
        return entities.stream()
                .filter(BaseEntity::isLive)
                .map(entity -> entity.getId().toString())
                .toList();
    }
}
