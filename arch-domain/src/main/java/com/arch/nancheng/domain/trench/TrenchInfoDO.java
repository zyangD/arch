package com.arch.nancheng.domain.trench;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Date;

/**
 * 探方信息实体类
 * 对应数据库表 trench_info
 */
@TableName(value = "trench_info", autoResultMap = true)
@Data
public class TrenchInfoDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 探方编号（业务唯一键）
     */
    private String trenchCode;

    /**
     * 发掘区号
     */
    private String areaCode;

    /**
     * 探方负责人编号，如 NC_001
     */
    private String leaderCode;

    /**
     * 探方负责人姓名
     */
    @TableField("LEADER_NAME")
    private String leaderName;

    /**
     * 年度，如 2026
     */
    private Integer year;

    /**
     * 发掘经过（长文本描述）
     */
    private String excaProcess;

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
