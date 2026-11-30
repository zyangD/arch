package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 遗迹详情 VO
 * <p>聚合遗迹基本信息及其关联的附件信息，用于按主键查询完整详情。</p>
 */
@Data
public class RelicInfoDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 遗迹基本信息（含派生字段：areaCode 工作区域 / leaderName 负责人） */
    private RelicInfoVO relicInfo;

    /** 遗迹附件信息 */
    private List<RelicAttachmentVO> attachments;
}
