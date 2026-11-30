package com.arch.nancheng.overview;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 数据总览定时统计任务
 * <p>应用启动后即时统计一次，之后每 30 分钟执行一次：
 * 查询探方总数与遗迹总数，并将结果刷新到 {@link OverviewStatsService} 缓存，
 * 供数据总览界面读取展示。</p>
 */
@Component
public class OverviewStatsScheduler implements InitializingBean {

    @Autowired
    private OverviewStatsService overviewStatsService;

    @Override
    public void afterPropertiesSet() {
        overviewStatsService.refresh();
    }

    /**
     * 每 30 分钟执行一次（每小时的第 0 分与第 30 分触发）。
     */
    @Scheduled(cron = "0 0/30 * * * ?")
    public void refreshOverview() {
        overviewStatsService.refresh();
    }
}
