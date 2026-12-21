package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 陶片数量统计表 VO
 * <p>由 {@link RelicPotteryCountDO} 转换而来，去除删除标志字段。</p>
 */
@Data
public class RelicPotteryCountVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 遗迹编号 */
    private String relicCode;

    /** 层位，空字符串表示未分层 */
    private String layerName;

    /** 陶质：1=夹砂，2=泥质 */
    private Integer textureType;

    /** 陶色：1=红，2=灰，3=褐，4=黑，5=黑皮，6=白，7=灰皮 */
    private Integer colorType;

    /** 胎色，空字符串表示无细分 */
    private String bodyColor;

    /** 纹饰名称 */
    private String patternName;

    /** 数量（件） */
    private BigDecimal pieceCount;

    /** 备注 */
    private String remark;

    /** 插入时间 */
    private Date createTime;

}
