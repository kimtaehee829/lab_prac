package kr.ac.syu.hnv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class HnVApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(HnVApplication.class, args);
        if (context.getEnvironment().getProperty("hnv.bootstrap-admin", Boolean.class, false)) {
            context.close();
        }
    }
}
