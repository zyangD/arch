package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;

/**
 * 遗迹信息新增/修改请求 VO
 * <p>供 Controller 以 JSON 请求体接收前端提交的遗迹基本信息，仅包含业务字段。</p>
 */
@Data
public class RelicInfoRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填，新增时为空由后端生成） */
    private String dbId;

    /** 遗迹编号（业务唯一键，必填） */
    private String relicCode;

    /** 探方编号，关联 trench_info.TRENCH_CODE（必填） */
    private String trenchCode;

    /** 遗迹名称 */
    private String relicName;

    /** 年代，如 商代 */
    private String era;

    /** 年度，如 2026 */
    private Integer year;

    /** 遗迹平面形状 */
    private String planeShape;

    /** 遗迹剖面形状 */
    private String profileShape;

    /** 开口层位 */
    private String openLayer;

    /** 扰乱情况 */
    private String disturbSituation;

    /** 发掘方式 */
    private String excavMethod;

    /** 堆积特点 */
    private String accumFeature;

    /** 与其他遗迹关系 */
    private String relicRelation;
}
