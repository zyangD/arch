package com.arch.nancheng.overview;

import com.arch.nancheng.common.response.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据总览控制器
 * <p>对外提供数据总览统计查询接口，返回定时任务维护的探方总数、遗迹总数与更新时间。</p>
 */
@RestController
@RequestMapping("/overview")
public class OverviewStatsController {

    @Autowired
    private OverviewStatsService overviewStatsService;

    /**
     * 查询数据总览统计值
     *
     * @return 探方总数、遗迹总数与最近更新时间
     */
    @GetMapping("/stats")
    public Result<OverviewStats> stats() {
        return Result.success(overviewStatsService.getStats());
    }
}
