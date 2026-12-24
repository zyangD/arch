package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.stratum.StratumInfoMapper;
import com.arch.nancheng.domain.stratum.StratumInfoDO;
import com.arch.nancheng.domain.stratum.StratumInfoDetailVO;
import com.arch.nancheng.domain.stratum.StratumInfoRequestVO;
import com.arch.nancheng.domain.stratum.StratumInfoVO;
import com.arch.nancheng.manager.StratumInfoManager;
import com.arch.nancheng.manager.assembles.StratumInfoManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 地层信息 Manager 实现类
 */
@Component
public class StratumInfoManagerImpl implements StratumInfoManager {

    @Autowired
    private StratumInfoMapper stratumInfoMapper;

    @Override
    public List<StratumInfoVO> selectAllPaged(long offset, long size, List<String> visibleCodes,
                                              String trenchCode, String stratumNo, String era, String leaderName) {
        return stratumInfoMapper.selectAllPaged(offset, size, visibleCodes, trenchCode, stratumNo, era, leaderName)
                .stream()
                .map(StratumInfoManagerAssembles::convertToStratumInfoVO)
                .collect(Collectors.toList());
    }

    @Override
    public long countAll(List<String> visibleCodes, String trenchCode, String stratumNo, String era, String leaderName) {
        return stratumInfoMapper.countAll(visibleCodes, trenchCode, stratumNo, era, leaderName);
    }

    @Override
    public StratumInfoDetailVO selectDetailByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        return StratumInfoManagerAssembles.convertToDetailVO(stratumInfoMapper.selectByDbId(dbId.trim()));
    }

    @Override
    public String selectTrenchCodeByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        return stratumInfoMapper.selectTrenchCodeByDbId(dbId.trim());
    }

    @Override
    public void saveStratumInfo(StratumInfoRequestVO requestVO) {
        StratumInfoDO stratumInfoDO = StratumInfoManagerAssembles.convertToStratumInfoDO(requestVO);
        Date now = new Date();
        stratumInfoDO.setCreateTime(now);
        stratumInfoDO.setUpdateTime(now);
        stratumInfoDO.setDeleteFlag(false);
        stratumInfoMapper.insert(stratumInfoDO);
    }

    @Override
    public void updateStratumInfo(StratumInfoRequestVO requestVO) {
        StratumInfoDO stratumInfoDO = StratumInfoManagerAssembles.convertToStratumInfoDO(requestVO);
        stratumInfoDO.setUpdateTime(new Date());
        stratumInfoMapper.updateById(stratumInfoDO);
    }

    @Override
    public void deleteStratumInfo(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return;
        }
        UpdateWrapper<StratumInfoDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("DB_ID", dbId.trim())
                .set("DELETE_FLAG", 1)
                .set("UPDATE_TIME", new Date());
        stratumInfoMapper.update(null, updateWrapper);
    }
}
