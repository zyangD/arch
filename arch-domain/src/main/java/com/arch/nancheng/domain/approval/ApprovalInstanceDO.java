package com.arch.nancheng.domain.approval;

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
 * 审批单实体类
 * <p>一条审批单对应一个业务对象的一次审批流转（探方/遗迹含初审轮与终审轮；日记仅一轮）。</p>
 */
@TableName(value = "approval_instance", autoResultMap = true)
@Data
public class ApprovalInstanceDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 业务类型（trench/relic/diary），见 ApprovalBizTypeEnum
     */
    @TableField("BIZ_TYPE")
    private String bizType;

    /**
     * 业务对象主键（trench_info/relic_info/diary_info 的 DB_ID）
     */
    @TableField("BIZ_ID")
    private String bizId;

    /**
     * 申请人编码
     */
    @TableField("APPLICANT_CODE")
    private String applicantCode;

    /**
     * 申请人姓名
     */
    @TableField("APPLICANT_NAME")
    private String applicantName;

    /**
     * 审批状态（0保存/1审批中/2初审通过待终审/3终审中/4已通过/5已驳回），见 ApprovalStatusEnum
     */
    @TableField("STATUS")
    private Integer status;

    /**
     * 当前轮次：1=初审轮，2=终审轮
     */
    @TableField("CURRENT_ROUND")
    private Integer currentRound;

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
     * 删除标志：0=正常，1=已删除
     */
    @TableLogic
    private Boolean deleteFlag;
}
