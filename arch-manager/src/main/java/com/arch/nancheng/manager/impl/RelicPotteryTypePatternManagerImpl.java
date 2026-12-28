package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.RelicPotteryTypePatternMapper;
import com.arch.nancheng.domain.relic.RelicPotteryTypePatternDO;
import com.arch.nancheng.domain.relic.RelicPotteryTypePatternVO;
import com.arch.nancheng.manager.RelicPotteryTypePatternManager;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 陶片器型统计表 —— 器形行清单 Manager 实现类
 */
@Component
public class RelicPotteryTypePatternManagerImpl implements RelicPotteryTypePatternManager {

    /**
     * 器形行清单 Mapper，由 dao 层提供
     */
    @Autowired
    private RelicPotteryTypePatternMapper relicPotteryPieceCountPatternMapper;

    @Override
    public List<RelicPotteryTypePatternVO> selectByRelicCodeAndLayer(String relicCode, String layerName) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return new ArrayList<RelicPotteryTypePatternVO>();
        }
        String layer = layerName == null ? "" : layerName.trim();
        List<RelicPotteryTypePatternVO> result = new ArrayList<RelicPotteryTypePatternVO>();
        for (RelicPotteryTypePatternDO d
                : relicPotteryPieceCountPatternMapper.selectByRelicCodeAndLayer(relicCode.trim(), layer)) {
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
        relicPotteryPieceCountPatternMapper.deleteByRelicCodeAndLayer(relicCode.trim(), layer);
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
            RelicPotteryTypePatternDO d = new RelicPotteryTypePatternDO();
            d.setRelicCode(relicCode.trim());
            d.setLayerName(layer);
            d.setPatternName(trimmed);
            d.setSortNo(++sortNo);
            d.setCreateTime(now);
            d.setUpdateTime(now);
            d.setDeleteFlag(false);
            relicPotteryPieceCountPatternMapper.insert(d);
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
        QueryWrapper<RelicPotteryTypePatternDO> query = new QueryWrapper<>();
        String layer = layerName == null ? "" : layerName.trim();
        query.select("DB_ID")
                .eq("RELIC_CODE", relicCode.trim())
                .eq("LAYER_NAME", layer)
                .eq("PATTERN_NAME", patternName.trim());
        RelicPotteryTypePatternDO exist = relicPotteryPieceCountPatternMapper.selectOne(query);
        if (exist == null || exist.getDbId() == null) {
            return 0;
        }
        // ★ 物理删除：唯一索引 uk_type_relic_pattern 不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，后续写入同名器形将撞唯一键
        return relicPotteryPieceCountPatternMapper.deleteById(exist.getDbId());
    }

    @Override
    public int deleteByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        return relicPotteryPieceCountPatternMapper.deleteByRelicCode(relicCode.trim());
    }

    /**
     * DO → VO
     */
    private RelicPotteryTypePatternVO convert(RelicPotteryTypePatternDO d) {
        if (d == null) {
            return null;
        }
        RelicPotteryTypePatternVO v = new RelicPotteryTypePatternVO();
        v.setDbId(d.getDbId());
        v.setRelicCode(d.getRelicCode());
        v.setLayerName(d.getLayerName());
        v.setPatternName(d.getPatternName());
        v.setSortNo(d.getSortNo());
        return v;
    }

}
