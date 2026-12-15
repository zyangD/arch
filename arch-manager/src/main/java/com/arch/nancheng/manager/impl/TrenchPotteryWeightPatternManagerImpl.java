package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.trench.TrenchPotteryWeightPatternMapper;
import com.arch.nancheng.domain.trench.TrenchPotteryWeightPatternDO;
import com.arch.nancheng.domain.trench.TrenchPotteryWeightPatternVO;
import com.arch.nancheng.manager.TrenchPotteryWeightPatternManager;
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
public class TrenchPotteryWeightPatternManagerImpl implements TrenchPotteryWeightPatternManager {

    /**
     * 纹饰行清单 Mapper，由 dao 层提供
     */
    @Autowired
    private TrenchPotteryWeightPatternMapper trenchPotteryWeightPatternMapper;

    @Override
    public List<TrenchPotteryWeightPatternVO> selectByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return new ArrayList<TrenchPotteryWeightPatternVO>();
        }
        List<TrenchPotteryWeightPatternVO> result = new ArrayList<TrenchPotteryWeightPatternVO>();
        for (TrenchPotteryWeightPatternDO d
                : trenchPotteryWeightPatternMapper.selectByTrenchCode(trenchCode.trim())) {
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
        trenchPotteryWeightPatternMapper.deleteByTrenchCode(trenchCode.trim());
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
            TrenchPotteryWeightPatternDO d = new TrenchPotteryWeightPatternDO();
            d.setTrenchCode(trenchCode.trim());
            d.setPatternName(trimmed);
            d.setSortNo(++sortNo);
            d.setCreateTime(now);
            d.setUpdateTime(now);
            d.setDeleteFlag(false);
            trenchPotteryWeightPatternMapper.insert(d);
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
        QueryWrapper<TrenchPotteryWeightPatternDO> query = new QueryWrapper<>();
        query.select("DB_ID")
                .eq("TRENCH_CODE", trenchCode.trim())
                .eq("PATTERN_NAME", patternName.trim());
        TrenchPotteryWeightPatternDO exist = trenchPotteryWeightPatternMapper.selectOne(query);
        if (exist == null || exist.getDbId() == null) {
            return 0;
        }
        // ★ 物理删除：唯一索引 uk_trench_pattern 不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，后续写入同名纹饰将撞唯一键
        return trenchPotteryWeightPatternMapper.deleteById(exist.getDbId());
    }

    /**
     * DO → VO
     */
    private TrenchPotteryWeightPatternVO convert(TrenchPotteryWeightPatternDO d) {
        if (d == null) {
            return null;
        }
        TrenchPotteryWeightPatternVO v = new TrenchPotteryWeightPatternVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setPatternName(d.getPatternName());
        v.setSortNo(d.getSortNo());
        return v;
    }

}
