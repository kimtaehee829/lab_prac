package kr.ac.syu.hnv.domain.dashboard.service;

import kr.ac.syu.hnv.domain.dashboard.dto.DashboardResponse;
import kr.ac.syu.hnv.domain.member.entity.Member;
import kr.ac.syu.hnv.domain.member.repository.MemberRepository;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.domain.news.entity.NewsStatus;
import kr.ac.syu.hnv.domain.news.repository.NewsRepository;
import kr.ac.syu.hnv.domain.theme.entity.Theme;
import kr.ac.syu.hnv.domain.theme.repository.ThemeRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private static final int RECENT_LIMIT = 10;

    private final NewsRepository newsRepository;
    private final MemberRepository memberRepository;
    private final ThemeRepository themeRepository;

    public DashboardResponse getDashboard() {
        List<News> news = newsRepository.findAllByDeletedAtIsNull();
        List<Member> members = memberRepository.findAllByDeletedAtIsNull();
        List<Theme> themes = themeRepository.findAllByDeletedAtIsNull();

        List<DashboardResponse.RecentChange> changes = new ArrayList<>();
        news.forEach(item -> changes.add(DashboardResponse.RecentChange.of("news", item.getTitle(), item)));
        members.forEach(item -> changes.add(DashboardResponse.RecentChange.of("members", item.getNameEn(), item)));
        themes.forEach(item -> changes.add(DashboardResponse.RecentChange.of("themes", item.getTitle(), item)));
        changes.sort(Comparator.comparing(DashboardResponse.RecentChange::updatedAt, Comparator.reverseOrder()));

        long drafts = news.stream().filter(item -> item.getStatus() == NewsStatus.DRAFT).count();
        return new DashboardResponse(news.size(), members.size(), themes.size(), drafts,
                changes.stream().limit(RECENT_LIMIT).toList());
    }
}
