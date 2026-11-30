package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 探方绘图登记信息 VO
 * <p>由 {@link TrenchDrawingRegisterDO} 转换而来，去除删除标志与更新时间字段。</p>
 */
@Data
public class TrenchDrawingRegisterVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 绘图号 */
    private String drawingCode;

    /** 类型（总平面图/四壁图/层下平面图） */
    private String drawingType;

    /** 图名 */
    private String drawingName;

    /** 比例，如 1:100 */
    private String scale;

    /** 绘图时间 */
    private LocalDateTime drawingTime;

    /** 绘图方式 */
    private String drawingMethod;

    /** 绘图人 */
    private String draftsman;

    /** 备注 */
    private String remark;

    /** 登记序号（按探方+模块累计） */
    private Integer seqNo;

    /** 插入时间 */
    private Date createTime;
}
