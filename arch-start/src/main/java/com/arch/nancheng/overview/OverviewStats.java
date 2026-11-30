package com.arch.nancheng.overview;

import java.util.List;

/**
 * 数据总览统计值载体
 * <p>承载定时任务计算出的探方总数、遗迹总数、登记模块占比、遗迹年代构成及最近一次更新时间，
 * 供数据总览界面读取展示。</p>
 */
public class OverviewStats {

    /** 探方总数（未删除探方记录数） */
    private long trenchTotal;

    /** 遗迹总数（未删除遗迹记录数） */
    private long relicTotal;

    /** 最近一次统计更新时间，格式 yyyy-MM-dd HH:mm:ss */
    private String lastUpdated;

    /** 探方登记模块占比（各登记子表未删除记录数构成） */
    private List<PieSlice> trenchModuleProportion;

    /** 遗迹年代构成（按 ERA 分组的遗迹数量构成） */
    private List<PieSlice> relicEraComposition;

    public OverviewStats() {
    }

    public OverviewStats(long trenchTotal, long relicTotal, String lastUpdated) {
        this.trenchTotal = trenchTotal;
        this.relicTotal = relicTotal;
        this.lastUpdated = lastUpdated;
    }

    public long getTrenchTotal() {
        return trenchTotal;
    }

    public void setTrenchTotal(long trenchTotal) {
        this.trenchTotal = trenchTotal;
    }

    public long getRelicTotal() {
        return relicTotal;
    }

    public void setRelicTotal(long relicTotal) {
        this.relicTotal = relicTotal;
    }

    public String getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(String lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    public List<PieSlice> getTrenchModuleProportion() {
        return trenchModuleProportion;
    }

    public void setTrenchModuleProportion(List<PieSlice> trenchModuleProportion) {
        this.trenchModuleProportion = trenchModuleProportion;
    }

    public List<PieSlice> getRelicEraComposition() {
        return relicEraComposition;
    }

    public void setRelicEraComposition(List<PieSlice> relicEraComposition) {
        this.relicEraComposition = relicEraComposition;
    }
}
