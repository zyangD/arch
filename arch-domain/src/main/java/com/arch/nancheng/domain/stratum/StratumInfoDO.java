package com.arch.nancheng.domain.stratum;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 地层信息实体类
 * 对应数据库表 stratum_info
 * <p>
 * areaCode / leaderName / leaderCode 为关联探方（trench_info）的派生字段，
 * 通过列表查询的 LEFT JOIN 获取，不参与本表增删改，故标记 exist = false。
 * </p>
 */
@TableName(value = "stratum_info", autoResultMap = true)
@Data
public class StratumInfoDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 探方编号，关联 trench_info.TRENCH_CODE */
    private String trenchCode;

    /** 地层序号（自由文本，如①、②、③） */
    private String stratumNo;

    /** 年代 */
    private String era;

    /** 土质 */
    private String soilTexture;

    /** 土色 */
    private String soilColor;

    /** 包含物 */
    private String inclusions;

    /** 厚度（单位：米，3位小数） */
    private BigDecimal thickness;

    /** 分布范围 */
    private String distributionRange;

    /** 地层堆积成因及特点 */
    private String accumulationFeature;

    /** 工作区域（派生字段，来自关联探方 trench_info.AREA_CODE） */
    @TableField(exist = false)
    private String areaCode;

    /** 负责人姓名（派生字段，来自关联探方 trench_info.LEADER_NAME） */
    @TableField(exist = false)
    private String leaderName;

    /** 负责人编号（派生字段，来自关联探方 trench_info.LEADER_CODE） */
    @TableField(exist = false)
    private String leaderCode;

    /** 插入时间 */
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;

    /** 更新时间 */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;

    /** 删除标志：0=正常，1=已删除 */
    @TableLogic
    private Boolean deleteFlag;
}
