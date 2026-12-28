package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.RelicBrickTileMapper;
import com.arch.nancheng.dao.relic.RelicBrickTileRowMapper;
import com.arch.nancheng.domain.relic.*;
import com.arch.nancheng.manager.RelicBrickTileManager;
import com.arch.nancheng.manager.assembles.RelicBrickTileManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/** 瓦片/砖块统计表 Manager 实现 */
@Component
public class RelicBrickTileManagerImpl implements RelicBrickTileManager {

    @Autowired
    private RelicBrickTileMapper mapper;
    @Autowired
    private RelicBrickTileRowMapper rowMapper;

    @Override
    public List<RelicBrickTileVO> listData(String relicCode, String layerName, Integer statType) {
        return mapper.selectByRelicCodeAndLayer(relicCode, layerName, statType).stream()
                .map(RelicBrickTileManagerAssembles::toVO).collect(Collectors.toList());
    }

    @Override
    public List<String> listLayers(String relicCode, Integer statType) {
        try { return mapper.selectLayers(relicCode, statType); }
        catch (Exception e) { return new ArrayList<String>(); }
    }

    @Override
    public int upsert(RelicBrickTileDO d) {
        if (d == null) return 0;
        Date now = new Date();
        QueryWrapper<RelicBrickTileDO> q = new QueryWrapper<>();
        q.select("DB_ID", "DELETE_FLAG")
                .eq("RELIC_CODE", d.getRelicCode())
                .eq("LAYER_NAME", norm(d.getLayerName()))
                .eq("STAT_TYPE", d.getStatType())
                .eq("GROUP_NAME", norm(d.getGroupName()))
                .eq("ROW_NAME", d.getRowName())
                .eq("CLAY_TYPE", d.getClayType());
        RelicBrickTileDO exist = mapper.selectOne(q);
        if (exist != null && exist.getDbId() != null) {
            UpdateWrapper<RelicBrickTileDO> u = new UpdateWrapper<>();
            u.eq("DB_ID", exist.getDbId())
                    .set("PIECE_COUNT", d.getPieceCount())
                    .set("REMARK", d.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            return mapper.update(null, u);
        }
        d.setCreateTime(now);
        d.setUpdateTime(now);
        d.setDeleteFlag(false);
        mapper.insert(d);
        return 1;
    }

    @Override
    public int upsertBatch(List<RelicBrickTileDO> list) {
        int n = 0;
        if (list != null) for (RelicBrickTileDO d : list) n += upsert(d);
        return n;
    }

    @Override
    public int deleteDataByLayer(String relicCode, String layerName, Integer statType) {
        return mapper.deleteByRelicCodeAndLayer(relicCode, norm(layerName), statType);
    }

    @Override
    public int deleteByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        String code = relicCode.trim();
        // ★ 物理删除：唯一索引不含 DELETE_FLAG，逻辑删除会占用唯一键
        return mapper.deleteByRelicCode(code) + rowMapper.deleteByRelicCode(code);
    }

    @Override
    public int deleteDataByDbId(String dbId) {
        return mapper.deleteById(dbId);
    }

    @Override
    public int deleteDataByRow(String relicCode, String layerName, Integer statType, String groupName, String rowName) {
        return mapper.deleteByRow(relicCode, norm(layerName), statType, norm(groupName), rowName);
    }

    @Override
    public String getRelicCodeByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) return null;
        RelicBrickTileDO d = mapper.selectByIdIncludeDeleted(dbId.trim());
        return d == null ? null : d.getRelicCode();
    }

    @Override
    public List<RelicBrickTileRowVO> listRows(String relicCode, String layerName, Integer statType) {
        try {
            return rowMapper.selectByRelicCodeAndLayer(relicCode, norm(layerName), statType).stream()
                    .map(RelicBrickTileManagerAssembles::toVO).collect(Collectors.toList());
        } catch (Exception e) { return new ArrayList<RelicBrickTileRowVO>(); }
    }

    @Override
    public int deleteRowsByLayer(String relicCode, String layerName, Integer statType) {
        return rowMapper.deleteByRelicCodeAndLayer(relicCode, norm(layerName), statType);
    }

    @Override
    public int deleteRow(String relicCode, String layerName, Integer statType, String groupName, String rowName) {
        return rowMapper.deleteByRow(relicCode, norm(layerName), statType, norm(groupName), rowName);
    }

    @Override
    public void rebuildRows(String relicCode, String layerName, Integer statType, List<RelicBrickTileRequestVO.Row> rows) {
        rowMapper.deleteByRelicCodeAndLayer(relicCode, norm(layerName), statType);
        if (rows == null) return;
        Date now = new Date();
        int sort = 0;
        for (RelicBrickTileRequestVO.Row r : rows) {
            if (r == null || r.getRowName() == null || r.getRowName().trim().isEmpty()) continue;
            RelicBrickTileRowDO d = new RelicBrickTileRowDO();
            d.setRelicCode(relicCode);
            d.setLayerName(norm(layerName));
            d.setStatType(statType);
            d.setGroupName(norm(r.getGroupName()));
            d.setRowName(r.getRowName().trim());
            d.setSortNo(r.getSortNo() != null ? r.getSortNo() : sort);
            d.setCreateTime(now);
            d.setUpdateTime(now);
            d.setDeleteFlag(false);
            rowMapper.insert(d);
            sort++;
        }
    }

    private static String norm(String s) { return s == null ? "" : s; }
}
