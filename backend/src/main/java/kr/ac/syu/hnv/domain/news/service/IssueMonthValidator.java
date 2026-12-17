package kr.ac.syu.hnv.domain.news.service;

import kr.ac.syu.hnv.global.exception.CustomException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.YearMonth;

/** 발행 월은 YYYY-MM 형식이며 서울 기준 이번 달까지만 허용한다. */
@Component
@RequiredArgsConstructor
public class IssueMonthValidator {

    private final Clock clock;

    public void validate(String month) {
        if (month == null || !month.matches("[0-9]{4}-(0[1-9]|1[0-2])")
                || YearMonth.parse(month).isAfter(YearMonth.now(clock))) {
            throw CustomException.invalid("issueMonth must be a valid month no later than the current Seoul month.");
        }
    }
}
