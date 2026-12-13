package com.pengcheng.mm.bootstrap.config;

import com.pengcheng.mm.bootstrap.service.MatchmakingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 匹配调度定时任务 —— 模拟服务端周期性 tick
 */
@Component
public class MatchTickScheduler {

    private static final Logger log = LoggerFactory.getLogger(MatchTickScheduler.class);

    private final MatchmakingService service;

    public MatchTickScheduler(MatchmakingService service) {
        this.service = service;
    }

    @Scheduled(fixedDelay = 3000)
    public void tick() {
        var tickets = service.tick();
        if (!tickets.isEmpty()) {
            log.info("[Tick] 本轮完成 {} 张对局票", tickets.size());
        }
    }
}
