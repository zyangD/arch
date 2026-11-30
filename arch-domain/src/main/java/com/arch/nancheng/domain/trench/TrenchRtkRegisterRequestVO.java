package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 探方 RTK 登记项请求 VO
 * <p>作为 RTK 数据新增 / 修改接口的入参，字段与 {@link TrenchRtkRegisterDO} 业务字段一一对应。</p>
 */
@Data
public class TrenchRtkRegisterRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填） */
    private String dbId;

    /** 探方编号（新增时必填） */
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

    /** 登记序号（按探方+模块累计，前端可不传，由后端赋值） */
    private Integer seqNo;

    /** 插入时间 */
    private Date createTime;
}
