package com.arch.nancheng.domain.diary;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 发掘日记实体类
 * 对应数据库表 diary_info
 * <p>除业务字段外，统一包含插入时间、更新时间与逻辑删除标志。</p>
 */
@TableName(value = "diary_info", autoResultMap = true)
@Data
public class DiaryInfoDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 用户编码，关联 user_info.USER_CODE
     */
    private String userCode;

    /**
     * 日记日期
     */
    @TableField(value = "DIARY_DATE", typeHandler = DateTypeHandler.class)
    private Date diaryDate;

    /**
     * 日记内容
     */
    @TableField("DIARY_CONTENT")
    private String content;

    /**
     * 天气（晴/多云/阴/雨/雪 等，录入时选填）
     */
    @TableField("DIARY_WEATHER")
    private String weather;

    /** 探方发掘进度 */
    @TableField("EXCAVATION_PROGRESS")
    private String excavationProgress;

    /** 层位关系及现象分析 */
    @TableField("STRATIGRAPHY_ANALYSIS")
    private String stratigraphyAnalysis;

    /** 遗迹清理情况 */
    @TableField("RELIC_CLEARANCE")
    private String relicClearance;

    /** 样品采集情况 */
    @TableField("SAMPLE_COLLECTION")
    private String sampleCollection;

    /** 记录完成情况 */
    @TableField("RECORD_COMPLETION")
    private String recordCompletion;

    /** 用工状况 */
    @TableField("LABOR_STATUS")
    private String laborStatus;

    /** 其他说明 */
    @TableField("OTHER_REMARKS")
    private String otherRemarks;

    /** 室内整理 */
    @TableField("INDOOR_SORTING")
    private String indoorSorting;

    /** 图片附件1存储文件名 */
    @TableField("IMAGE_1")
    private String image1;

    /** 图片附件2存储文件名 */
    @TableField("IMAGE_2")
    private String image2;

    /** 图片附件3存储文件名 */
    @TableField("IMAGE_3")
    private String image3;

    /**
     * 插入时间
     */
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;

    /**
     * 更新时间
     */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;

    /**
     * 审批状态（0保存/1审批中/2初审通过待终审/3终审中/4已通过/5已驳回），见 ApprovalStatusEnum
     */
    @TableField("STATUS")
    private Integer status;

    /**
     * 删除标志：0=正常，1=已删除
     */
    @TableLogic
    private Boolean deleteFlag;
}
