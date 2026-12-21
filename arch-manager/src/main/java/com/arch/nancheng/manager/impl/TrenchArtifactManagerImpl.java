package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.trench.TrenchArtifactMapper;
import com.arch.nancheng.domain.trench.TrenchArtifactDO;
import com.arch.nancheng.domain.trench.TrenchArtifactVO;
import com.arch.nancheng.manager.TrenchArtifactManager;
import com.arch.nancheng.manager.assembles.TrenchArtifactManagerAssembles;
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
public class TrenchArtifactManagerImpl implements TrenchArtifactManager {

    @Autowired
    private TrenchArtifactMapper mapper;

    @Override
    public List<TrenchArtifactVO> selectByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) return Collections.emptyList();
        return mapper.selectByTrenchCode(trenchCode.trim()).stream()
                .map(TrenchArtifactManagerAssembles::convert).collect(Collectors.toList());
    }

    @Override
    public List<TrenchArtifactVO> selectPage(String trenchCode, int offset, int limit) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) return Collections.emptyList();
        return mapper.selectPage(trenchCode.trim(), offset, limit).stream()
                .map(TrenchArtifactManagerAssembles::convert).collect(Collectors.toList());
    }

    @Override
    public int countByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) return 0;
        return mapper.countByTrenchCode(trenchCode.trim());
    }

    @Override
    public void save(TrenchArtifactDO d) {
        if (d == null) return;
        Date now = new Date();
        if (d.getDbId() != null && !d.getDbId().trim().isEmpty()) {
            // 单格编辑等场景只提交变更字段，这里只更新非 null 字段，
            // 避免把未提交的 ITEM_NO 等非空列置为 null 导致整行保存失败。
            UpdateWrapper<TrenchArtifactDO> update = new UpdateWrapper<>();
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
        // SORT_NO 为 NOT NULL 列：新增时未带序号则回落为 0（排序时同批数据按创建时间兜底）
        if (d.getSortNo() == null) d.setSortNo(0);
        mapper.insert(d);
    }

    @Override
    public int upsertBatch(List<TrenchArtifactDO> list) {
        if (list == null || list.isEmpty()) return 0;
        int n = 0;
        for (TrenchArtifactDO d : list) { save(d); n++; }
        return n;
    }

    @Override
    public int deleteByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) return 0;
        return mapper.deleteByTrenchCode(trenchCode.trim());
    }

    @Override
    public int deleteByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) return 0;
        return mapper.deleteById(dbId.trim());
    }

    @Override
    public String getTrenchCodeByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) return null;
        QueryWrapper<TrenchArtifactDO> q = new QueryWrapper<>();
        q.select("TRENCH_CODE").eq("DB_ID", dbId.trim());
        TrenchArtifactDO d = mapper.selectOne(q);
        return d == null ? null : d.getTrenchCode();
    }
}
