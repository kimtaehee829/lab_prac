package kr.ac.syu.hnv.domain.news.dto;

import kr.ac.syu.hnv.domain.news.entity.NewsStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record NewsStatusRequest(@NotNull NewsStatus status, @NotNull @PositiveOrZero Long version) {
}
