package kr.ac.syu.hnv;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class HnVApplication {
    public static void main(String[] args) {
        var context = SpringApplication.run(HnVApplication.class, args);
        if (context.getEnvironment().getProperty("hnv.bootstrap-admin", Boolean.class, false)) {
            context.close();
        }
    }
    @Bean Clock clock() { return Clock.tick(Clock.system(ZoneId.of("Asia/Seoul")),Duration.ofNanos(1000)); }
}
