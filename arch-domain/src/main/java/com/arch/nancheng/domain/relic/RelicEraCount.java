package com.arch.nancheng.domain.relic;

import lombok.Data;

/**
 * 遗迹年代构成统计结果
 * <p>承载按年代（ERA）分组后的计数，供数据总览"遗迹年代构成"扇形图使用。</p>
 */
@Data
public class RelicEraCount {

    /** 年代（未填写年代时聚合为"未填年代"） */
    private String era;

    /** 该年代下的遗迹数量 */
    private Long count;
}
