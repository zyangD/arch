package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.RelicStatSignatureMapper;
import com.arch.nancheng.domain.relic.RelicStatSignatureDO;
import com.arch.nancheng.manager.RelicStatSignatureManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 遗迹统计表导入签名信息 Manager 实现
 */
@Component
public class RelicStatSignatureManagerImpl implements RelicStatSignatureManager {

    @Autowired
    private RelicStatSignatureMapper relicStatSignatureMapper;

    @Override
    public RelicStatSignatureDO selectByKey(String relicCode, Integer fileType, String layerName) {
        if (relicCode == null || relicCode.trim().isEmpty() || fileType == null) {
            return null;
        }
        return relicStatSignatureMapper.selectByKey(relicCode.trim(), fileType,
                layerName == null ? "" : layerName.trim());
    }

    @Override
    public void saveOrUpdate(RelicStatSignatureDO signatureDO) {
        if (signatureDO == null || signatureDO.getRelicCode() == null || signatureDO.getFileType() == null) {
            return;
        }
        Date now = new Date();
        RelicStatSignatureDO exist = selectByKey(signatureDO.getRelicCode(), signatureDO.getFileType(),
                signatureDO.getLayerName());
        if (exist != null) {
            exist.setStatistician(signatureDO.getStatistician());
            exist.setFillTime(signatureDO.getFillTime());
            exist.setReviewer(signatureDO.getReviewer());
            exist.setUpdateTime(now);
            relicStatSignatureMapper.updateById(exist);
            return;
        }
        signatureDO.setCreateTime(now);
        signatureDO.setUpdateTime(now);
        signatureDO.setDeleteFlag(false);
        relicStatSignatureMapper.insert(signatureDO);
    }

    @Override
    public int deleteByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        return relicStatSignatureMapper.deleteByRelicCode(relicCode.trim());
    }

}
