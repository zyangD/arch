package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;

/** 瓦片/砖块统计表行清单 VO */
@Data
public class RelicBrickTileRowVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String dbId;
    private String relicCode;
    private String layerName;
    private Integer statType;
    private String groupName;
    private String rowName;
    private Integer sortNo;
}
