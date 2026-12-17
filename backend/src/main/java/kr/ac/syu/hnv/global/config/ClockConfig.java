package kr.ac.syu.hnv.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

@Configuration
public class ClockConfig {

    /** 발행 월 판정 기준은 서울 시간이며, DB 정밀도에 맞춰 마이크로초까지만 쓴다. */
    @Bean
    public Clock clock() {
        return Clock.tick(Clock.system(ZoneId.of("Asia/Seoul")), Duration.ofNanos(1000));
    }
}
