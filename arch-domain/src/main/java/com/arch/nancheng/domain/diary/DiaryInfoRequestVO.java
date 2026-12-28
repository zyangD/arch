package com.arch.nancheng.domain.diary;

import lombok.Data;

import java.io.Serializable;

/**
 * 发掘日记新增/修改请求 VO
 * <p>供 Controller 以 JSON 请求体接收前端提交的日记信息，仅包含业务字段。</p>
 */
@Data
public class DiaryInfoRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（修改时可用，新增时为空由后端生成） */
    private String dbId;

    /** 用户编码（新增时由后端根据登录会话填充，前端无需传） */
    private String userCode;

    /** 日记日期，形如 2026-09-03 */
    private String diaryDate;

    /** 日记内容 */
    private String content;

    /** 天气（选填，录入日记时选择的天气情况） */
    private String weather;

    /** 探方发掘进度 */
    private String excavationProgress;

    /** 层位关系及现象分析 */
    private String stratigraphyAnalysis;

    /** 遗迹清理情况 */
    private String relicClearance;

    /** 样品采集情况 */
    private String sampleCollection;

    /** 记录完成情况 */
    private String recordCompletion;

    /** 用工状况 */
    private String laborStatus;

    /** 其他说明 */
    private String otherRemarks;

    /** 室内整理 */
    private String indoorSorting;
}
