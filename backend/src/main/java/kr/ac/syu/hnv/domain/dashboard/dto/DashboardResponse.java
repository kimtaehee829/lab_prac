package kr.ac.syu.hnv.domain.dashboard.dto;

import kr.ac.syu.hnv.global.common.BaseEntity;

import java.time.Instant;
import java.util.List;

public record DashboardResponse(int newsCount, int memberCount, int themeCount, long draftNewsCount,
                                List<RecentChange> recentChanges) {

    public record RecentChange(String id, String type, String title, Instant updatedAt) {

        public static RecentChange of(String type, String title, BaseEntity entity) {
            return new RecentChange(entity.getId().toString(), type, title, entity.getUpdatedAt());
        }
    }
}
