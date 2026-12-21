package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 瓦片/砖块统计表请求 VO
 * <p>承载单格保存与批量导入两种场景。批量导入用 {@link #items} 一次提交，
 * {@link #rowRows} 为行清单（行集合与行序的唯一真相，按文档实际内容生成）。</p>
 */
@Data
public class RelicBrickTileRequestVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String dbId;
    private String relicCode;
    private String layerName;
    /** 1=瓦片 2=砖块 */
    private Integer statType;
    private String groupName;
    private String rowName;
    private Integer clayType;
    private BigDecimal pieceCount;
    private String remark;

    /** cover=按键覆盖；replace=先清空该遗迹该层位该类型再写入 */
    private String mode;

    /** 行清单：{groupName, rowName, sortNo}，按文档顺序 */
    private List<Row> rowRows;

    /** 批量导入数据项 */
    private List<Item> items;

    @Data
    public static class Item implements Serializable {
        private static final long serialVersionUID = 1L;
        private String groupName;
        private String rowName;
        private Integer clayType;
        private BigDecimal pieceCount;
        private String remark;
    }

    @Data
    public static class Row implements Serializable {
        private static final long serialVersionUID = 1L;
        private String groupName;
        private String rowName;
        private Integer sortNo;
    }

    public List<Item> newItems() { return new ArrayList<Item>(); }
    public List<Row> newRows() { return new ArrayList<Row>(); }
}
