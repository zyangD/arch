package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/** 瓦片/砖块统计表数据 VO */
@Data
public class RelicBrickTileVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String dbId;
    private String relicCode;
    private String layerName;
    private Integer statType;
    private String groupName;
    private String rowName;
    private Integer clayType;
    private BigDecimal pieceCount;
    private String remark;
    private Date createTime;
}
