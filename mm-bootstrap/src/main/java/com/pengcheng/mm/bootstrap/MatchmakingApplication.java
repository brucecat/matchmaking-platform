package com.pengcheng.mm.bootstrap;

import com.pengcheng.mm.bootstrap.service.MatchmakingService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 匹配与对局编排平台启动入口
 */
@SpringBootApplication
@EnableScheduling
public class MatchmakingApplication {

    public static void main(String[] args) {
        SpringApplication.run(MatchmakingApplication.class, args);
    }

    @Bean
    public MatchmakingService matchmakingService() {
        return new MatchmakingService();
    }
}
