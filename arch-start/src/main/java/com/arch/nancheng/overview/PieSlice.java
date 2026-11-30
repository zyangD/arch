package com.arch.nancheng.overview;

import lombok.Data;

/**
 * 扇形图（饼图）单条切片数据
 * <p>承载数据总览中各类占比图表的标签与数值，例如"探方登记模块占比""遗迹年代构成"。</p>
 */
@Data
public class PieSlice {

    /** 切片标签（模块名 / 年代名） */
    private String label;

    /** 切片对应数值（记录数） */
    private long value;

    public PieSlice() {
    }

    public PieSlice(String label, long value) {
        this.label = label;
        this.value = value;
    }
}
