package com.arch.nancheng.manager;

import com.arch.nancheng.domain.relic.*;

import java.util.List;

/** 瓦片/砖块统计表 Manager 接口（数据 + 行清单） */
public interface RelicBrickTileManager {

    List<RelicBrickTileVO> listData(String relicCode, String layerName, Integer statType);

    List<String> listLayers(String relicCode, Integer statType);

    /** 单格 upsert；返回影响行数 */
    int upsert(RelicBrickTileDO d);

    int upsertBatch(List<RelicBrickTileDO> list);

    /** 物理删除某遗迹某层位某类型全部数据 */
    int deleteDataByLayer(String relicCode, String layerName, Integer statType);

    /** 删除遗迹时物理清空该遗迹全部砖瓦数据及行清单（跨层位、跨类型） */
    int deleteByRelicCode(String relicCode);

    int deleteDataByDbId(String dbId);

    int deleteDataByRow(String relicCode, String layerName, Integer statType, String groupName, String rowName);

    String getRelicCodeByDbId(String dbId);

    /* ---- 行清单 ---- */
    List<RelicBrickTileRowVO> listRows(String relicCode, String layerName, Integer statType);

    int deleteRowsByLayer(String relicCode, String layerName, Integer statType);

    int deleteRow(String relicCode, String layerName, Integer statType, String groupName, String rowName);

    /** 重建行清单（先物理删除该遗迹该层位该类型的全部行，再按 names 顺序插入） */
    void rebuildRows(String relicCode, String layerName, Integer statType, List<RelicBrickTileRequestVO.Row> rows);
}
