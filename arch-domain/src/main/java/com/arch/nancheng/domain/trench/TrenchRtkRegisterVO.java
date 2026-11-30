package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 探方 RTK 登记信息 VO
 * <p>由 {@link TrenchRtkRegisterDO} 转换而来，去除删除标志与更新时间字段。</p>
 */
@Data
public class TrenchRtkRegisterVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 遗迹号 / 小件号 */
    private String relatedCode;

    /** 开口层位 */
    private String openLayer;

    /** 坐标，建议存「经度,纬度」或「x,y,z」 */
    private String coord;

    /** 点位名称 */
    private String pointName;

    /** 是否修改点位信息：0=否，1=是 */
    private Boolean modifyPointFlag;

    /** 是否二次打点：0=否，1=是 */
    private Boolean secondPointFlag;

    /** 是否补充点位：0=否，1=是 */
    private Boolean suppPointFlag;

    /** 记录时间 */
    private LocalDateTime recordTime;

    /** 备注 */
    private String remark;

    /** 登记序号（按探方+模块累计） */
    private Integer seqNo;

    /** 插入时间 */
    private Date createTime;
}
