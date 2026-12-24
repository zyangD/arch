package com.arch.nancheng.domain.stratum;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 地层信息新增/编辑请求 VO
 */
@Data
public class StratumInfoRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（编辑时必填，新增时为空） */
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
}
