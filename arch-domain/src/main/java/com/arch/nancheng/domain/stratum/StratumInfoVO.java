package com.arch.nancheng.domain.stratum;

import lombok.Data;

import java.io.Serializable;

/**
 * 地层信息列表 VO
 * <p>列表不展示厚度，故本 VO 不含 thickness；编辑回填走 {@link StratumInfoDetailVO}。</p>
 */
@Data
public class StratumInfoVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 地层序号 */
    private String stratumNo;

    /** 年代 */
    private String era;

    /** 工作区域（来自关联探方） */
    private String areaCode;

    /** 负责人姓名（来自关联探方） */
    private String leaderName;

    /** 负责人编号（来自关联探方，供前端行级权限判定） */
    private String leaderCode;
}
