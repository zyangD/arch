package com.arch.nancheng.domain.relic;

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
 * 遗迹信息实体类
 * 对应数据库表 relic_info
 * <p>
 * 其中 areaCode / leaderName 为关联探方（trench_info）的派生字段，
 * 通过列表查询的 LEFT JOIN 获取，不参与 relic_info 表本身的增删改，故标记 exist = false。
 * </p>
 */
@TableName(value = "relic_info", autoResultMap = true)
@Data
public class RelicInfoDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 遗迹编号（业务唯一键）
     */
    private String relicCode;

    /**
     * 探方编号，关联 trench_info.TRENCH_CODE
     */
    private String trenchCode;

    /**
     * 遗迹名称
     */
    private String relicName;

    /**
     * 年代，如 商代
     */
    private String era;

    /**
     * 年度，如 2026
     */
    private Integer year;

    /**
     * 遗迹平面形状
     */
    private String planeShape;

    /**
     * 遗迹剖面形状
     */
    private String profileShape;

    /**
     * 开口层位
     */
    private String openLayer;

    /**
     * 扰乱情况
     */
    private String disturbSituation;

    /**
     * 发掘方式
     */
    private String excavMethod;

    /**
     * 堆积特点
     */
    private String accumFeature;

    /**
     * 与其他遗迹关系
     */
    private String relicRelation;

    /**
     * 工作区域（派生字段，来自关联探方 trench_info.AREA_CODE）
     */
    @TableField(exist = false)
    private String areaCode;

    /**
     * 负责人姓名（派生字段，来自关联探方 trench_info.LEADER_NAME）
     */
    @TableField(exist = false)
    private String leaderName;

    /**
     * 负责人编号（派生字段，来自关联探方 trench_info.LEADER_CODE）
     * 供列表/编辑页判定「数据负责人 = 当前登录人」，落实学生/组长仅可编辑本人数据的规则。
     */
    @TableField(exist = false)
    private String leaderCode;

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
