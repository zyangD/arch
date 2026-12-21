package com.arch.nancheng.domain.relic;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 瓦片/砖块统计表数据 DO
 * <p>一行 = 某遗迹+某层位+某统计类型+某分组+某行标签+某列(clayType) 的数量。
 * stat_type：1=瓦片统计表、2=砖块统计表。
 * 瓦片：group_name=板瓦/筒瓦子类，row_name=纹饰，clay_type=1泥质红陶/2泥质灰陶；
 * 砖块：group_name=''，row_name=砖类型，clay_type=1（残块数量单列）。
 * 合计/百分比不落库，由前端按实时数据计算。</p>
 */
@TableName(value = "relic_brick_tile", autoResultMap = true)
@Data
public class RelicBrickTileDO implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    private String relicCode;
    private String layerName;
    /** 1=瓦片 2=砖块 */
    private Integer statType;
    private String groupName;
    private String rowName;
    /** 瓦片1=泥质红陶2=泥质灰陶；砖块1=残块数量 */
    private Integer clayType;
    private BigDecimal pieceCount;
    private String remark;

    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;
    @TableLogic
    private Boolean deleteFlag;
}
