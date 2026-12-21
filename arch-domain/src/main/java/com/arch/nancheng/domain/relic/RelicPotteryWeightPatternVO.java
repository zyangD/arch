package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;

/**
 * 陶片重量统计表 —— 纹饰行清单 VO
 * <p>对外暴露纹饰行的名称与行序，供前端渲染矩阵行、Word 导出重建数据行。</p>
 */
@Data
public class RelicPotteryWeightPatternVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 遗迹编号 */
    private String relicCode;

    /** 层位 */
    private String layerName;

    /** 纹饰名称（行标签） */
    private String patternName;

    /** 行序（升序） */
    private Integer sortNo;

}
