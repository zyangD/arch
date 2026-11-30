package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Date;

/**
 * 探方登记模块信息 VO
 * <p>由 {@link TrenchRegisterDO} 转换而来，去除删除标志与更新时间字段。</p>
 */
@Data
public class TrenchRegisterRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 登记类型：1=陶片，2=石块，3=人骨，4=兽骨，5=土样，6=炭粒，7=植硅石 */
    private Integer regType;

    /** 登记编号 */
    private String regCode;

    /** 取样单位（位置） */
    private String sampleUnit;

    /** 样本名称 */
    private String sampleName;

    /** 数量 */
    private Integer quantity;

    /** 采集者 */
    private String collector;

    /** 起始时间 */
    private LocalDate startDate;

    /** 结束时间 */
    private LocalDate endDate;

    /** 备注 */
    private String remark;

    /** 登记序号（按探方+模块累计，前端可不传，由后端赋值） */
    private Integer seqNo;

    /** 插入时间 */
    private Date createTime;
}
