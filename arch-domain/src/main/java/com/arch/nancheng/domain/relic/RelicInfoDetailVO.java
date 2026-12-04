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
    // 注：陶片重量统计表数据由前端调用独立的 /relic/listPotteryWeight 接口获取，不在详情接口中装配，
    //     以免该子表尚未建好时导致整个遗迹详情接口失败。
}
