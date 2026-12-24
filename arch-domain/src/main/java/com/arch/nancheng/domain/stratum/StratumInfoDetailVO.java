package com.arch.nancheng.domain.stratum;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 地层信息详情 VO（编辑回填用）
 * <p>包含列表 VO 的全部字段及厚度等完整表单字段。</p>
 */
@Data
public class StratumInfoDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 地层序号 */
    private String stratumNo;

    /** 年代 */
    private String era;

    /** 土质 */
    private String soilTexture;

    /** 土色 */
    private String soilColor;

    /** 包含物 */
    private String inclusions;

    /** 厚度（单位：米，3位小数） */
    private BigDecimal thickness;

    /** 分布范围 */
    private String distributionRange;

    /** 地层堆积成因及特点 */
    private String accumulationFeature;

    /** 工作区域（来自关联探方） */
    private String areaCode;

    /** 负责人姓名（来自关联探方） */
    private String leaderName;

    /** 负责人编号（来自关联探方） */
    private String leaderCode;
}
