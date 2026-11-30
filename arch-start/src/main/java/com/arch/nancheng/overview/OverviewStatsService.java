package com.arch.nancheng.overview;

import com.arch.nancheng.domain.relic.RelicEraCount;
import com.arch.nancheng.manager.RelicInfoManager;
import com.arch.nancheng.manager.TrenchInfoManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 数据总览统计服务
 * <p>缓存探方总数、遗迹总数、探方登记模块占比与遗迹年代构成，由定时任务 {@link OverviewStatsScheduler} 每 30 分钟刷新一次；
 * 首次访问（缓存为空）时也会触发一次即时统计，保证数据总览界面始终有值可展示。</p>
 */
@Service
public class OverviewStatsService {

    private final TrenchInfoManager trenchInfoManager;
    private final RelicInfoManager relicInfoManager;

    private volatile long trenchTotal = 0;
    private volatile long relicTotal = 0;
    private volatile String lastUpdated = null;
    private volatile List<PieSlice> trenchModuleProportion = new ArrayList<>();
    private volatile List<PieSlice> relicEraComposition = new ArrayList<>();

    @Autowired
    public OverviewStatsService(TrenchInfoManager trenchInfoManager, RelicInfoManager relicInfoManager) {
        this.trenchInfoManager = trenchInfoManager;
        this.relicInfoManager = relicInfoManager;
    }

    /**
     * 立即重新统计探方总数、遗迹总数，并刷新探方登记模块占比与遗迹年代构成，更新最近更新时间。
     */
    public synchronized void refresh() {
        this.trenchTotal = trenchInfoManager.countAll(null);
        this.relicTotal = relicInfoManager.countAll(null);
        this.trenchModuleProportion = buildTrenchModuleProportion();
        this.relicEraComposition = buildRelicEraComposition();
        this.lastUpdated = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    /**
     * 组装"探方登记模块占比"扇形图数据：
     * 将"探方登记表"(trench_register)按登记类型(regType)拆分为 7 个子项
     * （陶片/石块/人骨/兽骨/土样/炭粒/植硅石），再叠加其余登记模块（小件/绘图/摄影/RTK）。
     */
    private List<PieSlice> buildTrenchModuleProportion() {
        Map<String, Long> counts = trenchInfoManager.getRegistrationModuleCounts();
        Map<Integer, Long> regTypeCounts = trenchInfoManager.getTrenchRegisterTypeCounts();
        List<PieSlice> slices = new ArrayList<>();
        // 探方登记表按登记类型拆分：1=陶片, 2=石块, 3=人骨, 4=兽骨, 5=土样, 6=炭粒, 7=植硅石
        slices.add(new PieSlice("陶片登记", nullToZero(regTypeCounts.get(1))));
        slices.add(new PieSlice("石块登记", nullToZero(regTypeCounts.get(2))));
        slices.add(new PieSlice("人骨登记", nullToZero(regTypeCounts.get(3))));
        slices.add(new PieSlice("兽骨登记", nullToZero(regTypeCounts.get(4))));
        slices.add(new PieSlice("土样登记", nullToZero(regTypeCounts.get(5))));
        slices.add(new PieSlice("炭粒登记", nullToZero(regTypeCounts.get(6))));
        slices.add(new PieSlice("植硅石登记", nullToZero(regTypeCounts.get(7))));
        // 其余登记模块
        slices.add(new PieSlice("小件登记", nullToZero(counts.get("smallFind"))));
        slices.add(new PieSlice("绘图登记", nullToZero(counts.get("drawing"))));
        slices.add(new PieSlice("摄影登记", nullToZero(counts.get("photograph"))));
        slices.add(new PieSlice("RTK数据", nullToZero(counts.get("rtk"))));
        return slices;
    }

    /**
     * 组装"遗迹年代构成"扇形图数据：将后端按年代分组的结果转换为饼图切片。
     */
    private List<PieSlice> buildRelicEraComposition() {
        List<PieSlice> slices = new ArrayList<>();
        for (RelicEraCount row : relicInfoManager.countByEra()) {
            slices.add(new PieSlice(row.getEra(), nullToZero(row.getCount())));
        }
        return slices;
    }

    private long nullToZero(Long v) {
        return v == null ? 0L : v;
    }

    /**
     * 获取当前缓存的统计值；若尚未初始化则先触发一次统计。
     *
     * @return 当前数据总览统计值
     */
    public OverviewStats getStats() {
        if (lastUpdated == null) {
            refresh();
        }
        OverviewStats stats = new OverviewStats(trenchTotal, relicTotal, lastUpdated);
        stats.setTrenchModuleProportion(trenchModuleProportion);
        stats.setRelicEraComposition(relicEraComposition);
        return stats;
    }
}
