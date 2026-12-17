package kr.ac.syu.hnv.domain.news.dto;

import kr.ac.syu.hnv.domain.news.entity.NewsCategory;
import kr.ac.syu.hnv.domain.news.entity.NewsStatus;

public record NewsSearchCondition(NewsStatus status, NewsCategory category, String month, String year, String keyword) {
}
