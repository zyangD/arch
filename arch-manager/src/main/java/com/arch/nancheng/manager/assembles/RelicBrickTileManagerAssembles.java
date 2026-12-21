package com.arch.nancheng.manager.assembles;

import com.arch.nancheng.domain.relic.*;

import java.math.BigDecimal;

/** 瓦片/砖块统计表对象转换工具 */
public class RelicBrickTileManagerAssembles {

    public static RelicBrickTileVO toVO(RelicBrickTileDO d) {
        if (d == null) return null;
        RelicBrickTileVO v = new RelicBrickTileVO();
        v.setDbId(d.getDbId());
        v.setRelicCode(d.getRelicCode());
        v.setLayerName(d.getLayerName());
        v.setStatType(d.getStatType());
        v.setGroupName(norm(d.getGroupName()));
        v.setRowName(d.getRowName());
        v.setClayType(d.getClayType());
        v.setPieceCount(d.getPieceCount());
        v.setRemark(d.getRemark());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    public static RelicBrickTileDO toDO(RelicBrickTileRequestVO v) {
        if (v == null) return null;
        RelicBrickTileDO d = new RelicBrickTileDO();
        d.setDbId(v.getDbId());
        d.setRelicCode(v.getRelicCode());
        d.setLayerName(norm(v.getLayerName()));
        d.setStatType(v.getStatType());
        d.setGroupName(norm(v.getGroupName()));
        d.setRowName(v.getRowName());
        d.setClayType(v.getClayType());
        d.setPieceCount(v.getPieceCount() == null ? BigDecimal.ZERO : v.getPieceCount());
        d.setRemark(v.getRemark());
        return d;
    }

    public static RelicBrickTileDO toDO(RelicBrickTileRequestVO.Item item, String relicCode,
                                        String layerName, Integer statType) {
        if (item == null) return null;
        RelicBrickTileDO d = new RelicBrickTileDO();
        d.setRelicCode(relicCode);
        d.setLayerName(norm(layerName));
        d.setStatType(statType);
        d.setGroupName(norm(item.getGroupName()));
        d.setRowName(item.getRowName());
        d.setClayType(item.getClayType());
        d.setPieceCount(item.getPieceCount() == null ? BigDecimal.ZERO : item.getPieceCount());
        d.setRemark(item.getRemark());
        return d;
    }

    public static RelicBrickTileRowVO toVO(RelicBrickTileRowDO d) {
        if (d == null) return null;
        RelicBrickTileRowVO v = new RelicBrickTileRowVO();
        v.setDbId(d.getDbId());
        v.setRelicCode(d.getRelicCode());
        v.setLayerName(d.getLayerName());
        v.setStatType(d.getStatType());
        v.setGroupName(norm(d.getGroupName()));
        v.setRowName(d.getRowName());
        v.setSortNo(d.getSortNo());
        return v;
    }

    private static String norm(String s) { return s == null ? "" : s; }
}
