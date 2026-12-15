package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.trench.TrenchPotteryTypePatternMapper;
import com.arch.nancheng.domain.trench.TrenchPotteryTypePatternDO;
import com.arch.nancheng.domain.trench.TrenchPotteryTypePatternVO;
import com.arch.nancheng.manager.TrenchPotteryTypePatternManager;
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
public class TrenchPotteryTypePatternManagerImpl implements TrenchPotteryTypePatternManager {

    /**
     * 器形行清单 Mapper，由 dao 层提供
     */
    @Autowired
    private TrenchPotteryTypePatternMapper trenchPotteryPieceCountPatternMapper;

    @Override
    public List<TrenchPotteryTypePatternVO> selectByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return new ArrayList<TrenchPotteryTypePatternVO>();
        }
        List<TrenchPotteryTypePatternVO> result = new ArrayList<TrenchPotteryTypePatternVO>();
        for (TrenchPotteryTypePatternDO d
                : trenchPotteryPieceCountPatternMapper.selectByTrenchCode(trenchCode.trim())) {
            result.add(convert(d));
        }
        return result;
    }

    @Override
    public int rebuildByPatternNames(String trenchCode, List<String> patternNames) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return 0;
        }
        // 先清空旧行清单（物理删除，避免唯一键被逻辑删除行占用）
        trenchPotteryPieceCountPatternMapper.deleteByTrenchCode(trenchCode.trim());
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
            TrenchPotteryTypePatternDO d = new TrenchPotteryTypePatternDO();
            d.setTrenchCode(trenchCode.trim());
            d.setPatternName(trimmed);
            d.setSortNo(++sortNo);
            d.setCreateTime(now);
            d.setUpdateTime(now);
            d.setDeleteFlag(false);
            trenchPotteryPieceCountPatternMapper.insert(d);
            count++;
        }
        return count;
    }

    @Override
    public int deletePattern(String trenchCode, String patternName) {
        if (trenchCode == null || trenchCode.trim().isEmpty()
                || patternName == null || patternName.trim().isEmpty()) {
            return 0;
        }
        QueryWrapper<TrenchPotteryTypePatternDO> query = new QueryWrapper<>();
        query.select("DB_ID")
                .eq("TRENCH_CODE", trenchCode.trim())
                .eq("PATTERN_NAME", patternName.trim());
        TrenchPotteryTypePatternDO exist = trenchPotteryPieceCountPatternMapper.selectOne(query);
        if (exist == null || exist.getDbId() == null) {
            return 0;
        }
        // ★ 物理删除：唯一索引 uk_type_trench_pattern 不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，后续写入同名器形将撞唯一键
        return trenchPotteryPieceCountPatternMapper.deleteById(exist.getDbId());
    }

    /**
     * DO → VO
     */
    private TrenchPotteryTypePatternVO convert(TrenchPotteryTypePatternDO d) {
        if (d == null) {
            return null;
        }
        TrenchPotteryTypePatternVO v = new TrenchPotteryTypePatternVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setPatternName(d.getPatternName());
        v.setSortNo(d.getSortNo());
        return v;
    }

}
