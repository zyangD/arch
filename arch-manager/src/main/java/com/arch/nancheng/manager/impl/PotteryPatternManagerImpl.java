package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.PotteryPatternMapper;
import com.arch.nancheng.domain.relic.PotteryPatternDO;
import com.arch.nancheng.domain.relic.PotteryPatternVO;
import com.arch.nancheng.manager.PotteryPatternManager;
import com.arch.nancheng.manager.assembles.RelicPotteryWeightManagerAssembles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 陶片纹饰字典 Manager 实现类
 */
@Component
public class PotteryPatternManagerImpl implements PotteryPatternManager {

    /**
     * 陶片纹饰字典 Mapper，由 dao 层提供
     */
    @Autowired
    private PotteryPatternMapper potteryPatternMapper;

    @Override
    public List<PotteryPatternVO> selectAllOrdered() {
        return potteryPatternMapper.selectAllOrdered().stream()
                .map(RelicPotteryWeightManagerAssembles::convertToPotteryPatternVO)
                .collect(Collectors.toList());
    }

    @Override
    public PotteryPatternVO selectByPatternName(String patternName) {
        if (patternName == null || patternName.trim().isEmpty()) {
            return null;
        }
        return RelicPotteryWeightManagerAssembles.convertToPotteryPatternVO(
                potteryPatternMapper.selectByPatternName(patternName.trim()));
    }

    @Override
    public PotteryPatternVO ensurePattern(String patternName) {
        if (patternName == null || patternName.trim().isEmpty()) {
            return null;
        }
        String name = patternName.trim();
        PotteryPatternVO exist = selectByPatternName(name);
        if (exist != null) {
            return exist;
        }
        // 新增：排序号取当前最大值 +1，保证新纹饰排在末尾
        List<PotteryPatternVO> all = selectAllOrdered();
        int maxSort = 0;
        for (PotteryPatternVO v : all) {
            if (v.getSortNo() != null && v.getSortNo() > maxSort) {
                maxSort = v.getSortNo();
            }
        }
        PotteryPatternDO d = new PotteryPatternDO();
        d.setPatternName(name);
        d.setSortNo(maxSort + 1);
        d.setRemark(null);
        d.setCreateTime(new Date());
        d.setUpdateTime(new Date());
        d.setDeleteFlag(false);
        potteryPatternMapper.insert(d);
        return RelicPotteryWeightManagerAssembles.convertToPotteryPatternVO(d);
    }

}
