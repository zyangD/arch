package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;

/**
 * 陶片器型统计表 —— 器形行清单 VO
 * <p>对外暴露器形行的名称与行序，供前端渲染矩阵行、Word 导出重建数据行。</p>
 */
@Data
public class TrenchPotteryTypePatternVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 遗迹编号 */
    private String trenchCode;

    /** 器形名称（行标签） */
    private String patternName;

    /** 行序（升序） */
    private Integer sortNo;

}
