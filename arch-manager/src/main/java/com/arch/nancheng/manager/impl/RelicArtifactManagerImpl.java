package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.RelicArtifactMapper;
import com.arch.nancheng.domain.relic.RelicArtifactDO;
import com.arch.nancheng.domain.relic.RelicArtifactVO;
import com.arch.nancheng.manager.RelicArtifactManager;
import com.arch.nancheng.manager.assembles.RelicArtifactManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/** 出土器物登记表 Manager 实现 */
@Component
public class RelicArtifactManagerImpl implements RelicArtifactManager {

    @Autowired
    private RelicArtifactMapper mapper;

    @Override
    public List<RelicArtifactVO> selectByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) return Collections.emptyList();
        return mapper.selectByRelicCode(relicCode.trim()).stream()
                .map(RelicArtifactManagerAssembles::convert).collect(Collectors.toList());
    }

    @Override
    public List<RelicArtifactVO> selectPage(String relicCode, int offset, int limit) {
        if (relicCode == null || relicCode.trim().isEmpty()) return Collections.emptyList();
        return mapper.selectPage(relicCode.trim(), offset, limit).stream()
                .map(RelicArtifactManagerAssembles::convert).collect(Collectors.toList());
    }

    @Override
    public int countByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) return 0;
        return mapper.countByRelicCode(relicCode.trim());
    }

    @Override
    public void save(RelicArtifactDO d) {
        if (d == null) return;
        Date now = new Date();
        if (d.getDbId() != null && !d.getDbId().trim().isEmpty()) {
            // 单格编辑等场景只提交变更字段，这里只更新非 null 字段，
            // 避免把未提交的 ITEM_NO 等非空列置为 null 导致整行保存失败。
            UpdateWrapper<RelicArtifactDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", d.getDbId());
            if (d.getItemNo() != null) update.set("ITEM_NO", d.getItemNo());
            if (d.getCategory() != null) update.set("CATEGORY", d.getCategory());
            if (d.getItemName() != null) update.set("ITEM_NAME", d.getItemName());
            if (d.getQuantity() != null) update.set("QUANTITY", d.getQuantity());
            if (d.getCondition() != null) update.set("CONDITION_TYPE", d.getCondition());
            if (d.getLayerName() != null) update.set("LAYER_NAME", d.getLayerName());
            if (d.getEra() != null) update.set("ERA", d.getEra());
            if (d.getInspector() != null) update.set("INSPECTOR", d.getInspector());
            if (d.getRemark() != null) update.set("REMARK", d.getRemark());
            if (d.getSortNo() != null) update.set("SORT_NO", d.getSortNo());
            update.set("UPDATE_TIME", now);
            mapper.update(null, update);
            return;
        }
        d.setCreateTime(now);
        d.setUpdateTime(now);
        d.setDeleteFlag(false);
        mapper.insert(d);
    }

    @Override
    public int upsertBatch(List<RelicArtifactDO> list) {
        if (list == null || list.isEmpty()) return 0;
        int n = 0;
        for (RelicArtifactDO d : list) { save(d); n++; }
        return n;
    }

    @Override
    public int deleteByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) return 0;
        return mapper.deleteByRelicCode(relicCode.trim());
    }

    @Override
    public int deleteByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) return 0;
        return mapper.deleteById(dbId.trim());
    }

    @Override
    public String getRelicCodeByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) return null;
        QueryWrapper<RelicArtifactDO> q = new QueryWrapper<>();
        q.select("RELIC_CODE").eq("DB_ID", dbId.trim());
        RelicArtifactDO d = mapper.selectOne(q);
        return d == null ? null : d.getRelicCode();
    }
}
