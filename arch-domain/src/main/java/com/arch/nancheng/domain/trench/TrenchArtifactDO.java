package com.arch.nancheng.domain.trench;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/**
 * 出土器物登记表 DO（遗迹级行式清单）。
 * 一行代表一件/一类出土器物，字段与附件 H398出土器物登记表.doc 列一致。
 */
@TableName(value = "trench_artifact", autoResultMap = true)
@Data
public class TrenchArtifactDO implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;
    /** 遗迹编号 */
    private String trenchCode;
    /** 表格编号（附件序号） */
    private Integer itemNo;
    /** 类别：石/角/蚌/陶/骨/铜/铁等 */
    private String category;
    /** 器物名称 */
    private String itemName;
    /** 数量 */
    private Integer quantity;
    /** 现状：整/破/残（列名 CONDITION_TYPE，避免与 SQL 保留字 CONDITION 冲突） */
    @TableField("CONDITION_TYPE")
    private String condition;
    /** 层次 */
    private String layerName;
    /** 时代 */
    private String era;
    /** 验收人 */
    private String inspector;
    /** 备注 */
    private String remark;
    /** 排序号（导入顺序） */
    private Integer sortNo;
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;
    private Boolean deleteFlag;
}
