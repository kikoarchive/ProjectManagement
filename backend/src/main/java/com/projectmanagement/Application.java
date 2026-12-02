package com.projectmanagement;
import java.time.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        var context = SpringApplication.run(Application.class,args);
        if (java.util.List.of(args).contains("--replace-demo")) context.close();
    }
    @Bean Clock clock() { return Clock.system(ZoneId.of("Europe/Kyiv")); }
}
