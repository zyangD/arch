package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Date;

/**
 * 探方小件出土登记项请求 VO
 * <p>作为小件登记新增 / 修改接口的入参，字段与 {@link TrenchSmallFindRegisterDO} 业务字段一一对应。</p>
 */
@Data
public class TrenchSmallFindRegisterRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填） */
    private String dbId;

    /** 探方编号（新增时必填） */
    private String trenchCode;

    /** 出土编号 */
    private String findCode;

    /** 器物名称 */
    private String artifactName;

    /** 质地：0=石，1=骨，2=陶，3=铜，4=铁，5=砖，6=瓦，7=蚌，8=角，9=牙 */
    private Integer texture;

    /** 数量 */
    private Integer quantity;

    /** RTK 点位编号 */
    private String rtkCode;

    /** 小件坐标-西(米) */
    private String coordWest;

    /** 小件坐标-南(米) */
    private String coordSouth;

    /** 小件坐标-深(米) */
    private String coordDepth;

    /** 日期 */
    private LocalDate recordDate;

    /** 备注 */
    private String remark;

    /** 登记序号（按探方+模块累计，前端可不传，由后端赋值） */
    private Integer seqNo;

    /** 插入时间 */
    private Date createTime;
}
