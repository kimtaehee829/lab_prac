package kr.ac.syu.hnv.domain.news.service;

import static org.assertj.core.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import kr.ac.syu.hnv.global.exception.CustomException;
import org.junit.jupiter.api.Test;

class IssueMonthValidatorTests {

    @Test
    void monthBoundaryUsesTheSeoulClock() {
        Clock clock = Clock.fixed(Instant.parse("2026-02-28T15:00:00Z"), ZoneId.of("Asia/Seoul"));
        IssueMonthValidator validator = new IssueMonthValidator(clock);

        validator.validate("2026-03");
        assertThatThrownBy(() -> validator.validate("2026-04")).isInstanceOf(CustomException.class);
        assertThatThrownBy(() -> validator.validate("2026-13")).isInstanceOf(CustomException.class);
    }
}
