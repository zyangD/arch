package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.RelicPotteryWeightPatternMapper;
import com.arch.nancheng.domain.relic.RelicPotteryWeightPatternDO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightPatternVO;
import com.arch.nancheng.manager.RelicPotteryWeightPatternManager;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 陶片重量统计表 —— 纹饰行清单 Manager 实现类
 */
@Component
public class RelicPotteryWeightPatternManagerImpl implements RelicPotteryWeightPatternManager {

    /**
     * 纹饰行清单 Mapper，由 dao 层提供
     */
    @Autowired
    private RelicPotteryWeightPatternMapper relicPotteryWeightPatternMapper;

    @Override
    public List<RelicPotteryWeightPatternVO> selectByRelicCodeAndLayer(String relicCode, String layerName) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return new ArrayList<RelicPotteryWeightPatternVO>();
        }
        String layer = layerName == null ? "" : layerName.trim();
        List<RelicPotteryWeightPatternVO> result = new ArrayList<RelicPotteryWeightPatternVO>();
        for (RelicPotteryWeightPatternDO d
                : relicPotteryWeightPatternMapper.selectByRelicCodeAndLayer(relicCode.trim(), layer)) {
            result.add(convert(d));
        }
        return result;
    }

    @Override
    public int rebuildByPatternNames(String relicCode, String layerName, List<String> patternNames) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        String layer = layerName == null ? "" : layerName.trim();
        // 先清空该层位旧行清单（物理删除，避免唯一键被逻辑删除行占用）
        relicPotteryWeightPatternMapper.deleteByRelicCodeAndLayer(relicCode.trim(), layer);
        if (patternNames == null || patternNames.isEmpty()) {
            return 0;
        }
        Date now = new Date();
        int sortNo = 0;
        int count = 0;
        for (String name : patternNames) {
            if (name == null) {
                continue;
            }
            String trimmed = name.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            RelicPotteryWeightPatternDO d = new RelicPotteryWeightPatternDO();
            d.setRelicCode(relicCode.trim());
            d.setLayerName(layer);
            d.setPatternName(trimmed);
            d.setSortNo(++sortNo);
            d.setCreateTime(now);
            d.setUpdateTime(now);
            d.setDeleteFlag(false);
            relicPotteryWeightPatternMapper.insert(d);
            count++;
        }
        return count;
    }

    @Override
    public int deletePattern(String relicCode, String layerName, String patternName) {
        if (relicCode == null || relicCode.trim().isEmpty()
                || patternName == null || patternName.trim().isEmpty()) {
            return 0;
        }
        QueryWrapper<RelicPotteryWeightPatternDO> query = new QueryWrapper<>();
        String layer = layerName == null ? "" : layerName.trim();
        query.select("DB_ID")
                .eq("RELIC_CODE", relicCode.trim())
                .eq("LAYER_NAME", layer)
                .eq("PATTERN_NAME", patternName.trim());
        RelicPotteryWeightPatternDO exist = relicPotteryWeightPatternMapper.selectOne(query);
        if (exist == null || exist.getDbId() == null) {
            return 0;
        }
        // ★ 物理删除：唯一索引 uk_relic_pattern 不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，后续写入同名纹饰将撞唯一键
        return relicPotteryWeightPatternMapper.deleteById(exist.getDbId());
    }

    @Override
    public int deleteByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        return relicPotteryWeightPatternMapper.deleteByRelicCode(relicCode.trim());
    }

    /**
     * DO → VO
     */
    private RelicPotteryWeightPatternVO convert(RelicPotteryWeightPatternDO d) {
        if (d == null) {
            return null;
        }
        RelicPotteryWeightPatternVO v = new RelicPotteryWeightPatternVO();
        v.setDbId(d.getDbId());
        v.setRelicCode(d.getRelicCode());
        v.setLayerName(d.getLayerName());
        v.setPatternName(d.getPatternName());
        v.setSortNo(d.getSortNo());
        return v;
    }

}
