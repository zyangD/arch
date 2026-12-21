package com.arch.nancheng.domain.relic;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/** 瓦片/砖块统计表行清单 DO：行集合与行序的唯一真相（纹饰/类型行按文档生成，可增删改） */
@TableName(value = "relic_brick_tile_row", autoResultMap = true)
@Data
public class RelicBrickTileRowDO implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;
    private String relicCode;
    private String layerName;
    /** 1=瓦片 2=砖块 */
    private Integer statType;
    private String groupName;
    private String rowName;
    private Integer sortNo;

    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;
    @TableLogic
    private Boolean deleteFlag;
}
