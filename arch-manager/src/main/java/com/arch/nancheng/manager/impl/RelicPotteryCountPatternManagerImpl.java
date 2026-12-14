package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.RelicPotteryCountPatternMapper;
import com.arch.nancheng.domain.relic.RelicPotteryCountPatternDO;
import com.arch.nancheng.domain.relic.RelicPotteryCountPatternVO;
import com.arch.nancheng.manager.RelicPotteryCountPatternManager;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 陶片数量统计表 —— 纹饰行清单 Manager 实现类
 */
@Component
public class RelicPotteryCountPatternManagerImpl implements RelicPotteryCountPatternManager {

    /**
     * 纹饰行清单 Mapper，由 dao 层提供
     */
    @Autowired
    private RelicPotteryCountPatternMapper relicPotteryPieceCountPatternMapper;

    @Override
    public List<RelicPotteryCountPatternVO> selectByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return new ArrayList<RelicPotteryCountPatternVO>();
        }
        List<RelicPotteryCountPatternVO> result = new ArrayList<RelicPotteryCountPatternVO>();
        for (RelicPotteryCountPatternDO d
                : relicPotteryPieceCountPatternMapper.selectByRelicCode(relicCode.trim())) {
            result.add(convert(d));
        }
        return result;
    }

    @Override
    public int rebuildByPatternNames(String relicCode, List<String> patternNames) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        // 先清空旧行清单（物理删除，避免唯一键被逻辑删除行占用）
        relicPotteryPieceCountPatternMapper.deleteByRelicCode(relicCode.trim());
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
            RelicPotteryCountPatternDO d = new RelicPotteryCountPatternDO();
            d.setRelicCode(relicCode.trim());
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
    public int deletePattern(String relicCode, String patternName) {
        if (relicCode == null || relicCode.trim().isEmpty()
                || patternName == null || patternName.trim().isEmpty()) {
            return 0;
        }
        QueryWrapper<RelicPotteryCountPatternDO> query = new QueryWrapper<>();
        query.select("DB_ID")
                .eq("RELIC_CODE", relicCode.trim())
                .eq("PATTERN_NAME", patternName.trim());
        RelicPotteryCountPatternDO exist = relicPotteryPieceCountPatternMapper.selectOne(query);
        if (exist == null || exist.getDbId() == null) {
            return 0;
        }
        // ★ 物理删除：唯一索引 uk_count_relic_pattern 不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，后续写入同名纹饰将撞唯一键
        return relicPotteryPieceCountPatternMapper.deleteById(exist.getDbId());
    }

    /**
     * DO → VO
     */
    private RelicPotteryCountPatternVO convert(RelicPotteryCountPatternDO d) {
        if (d == null) {
            return null;
        }
        RelicPotteryCountPatternVO v = new RelicPotteryCountPatternVO();
        v.setDbId(d.getDbId());
        v.setRelicCode(d.getRelicCode());
        v.setPatternName(d.getPatternName());
        v.setSortNo(d.getSortNo());
        return v;
    }

}
