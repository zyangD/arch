package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 探方摄影登记项请求 VO
 * <p>作为摄影登记新增 / 修改接口的入参，字段与 {@link TrenchPhotographRegisterDO} 业务字段一一对应。</p>
 */
@Data
public class TrenchPhotographRegisterRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填） */
    private String dbId;

    /** 探方编号（新增时必填） */
    private String trenchCode;

    /** 拍摄内容 */
    private String photoContent;

    /** 类型（四壁照/层下照） */
    private String photoType;

    /** 相机类型 */
    private String cameraType;

    /** 摄影号 */
    private String photoCode;

    /** 摄影方向 */
    private String photoDir;

    /** 天气 */
    private String weather;

    /** 拍摄时间 */
    private LocalDateTime shootTime;

    /** 拍摄者 */
    private String photographer;

    /** 备注 */
    private String remark;

    /** 登记序号（按探方+模块累计，前端可不传，由后端赋值） */
    private Integer seqNo;

    /** 插入时间 */
    private Date createTime;
}
