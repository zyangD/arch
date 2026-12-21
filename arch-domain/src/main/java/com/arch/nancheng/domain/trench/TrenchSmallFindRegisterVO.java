package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Date;

/**
 * 探方小件出土登记信息 VO
 * <p>由 {@link TrenchSmallFindRegisterDO} 转换而来，去除删除标志与更新时间字段。</p>
 */
@Data
public class TrenchSmallFindRegisterVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 探方编号 */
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

    /** 登记序号（按探方+模块累计） */
    private Integer seqNo;

    /** 插入时间 */
    private Date createTime;
}
