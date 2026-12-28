package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.relic.RelicStatSignatureDO;
import com.arch.nancheng.manager.RelicStatSignatureManager;
import com.arch.nancheng.service.RelicStatSignatureService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 遗迹统计表导入签名信息服务实现
 */
@Service
public class RelicStatSignatureServiceImpl implements RelicStatSignatureService {

    @Autowired
    private RelicStatSignatureManager relicStatSignatureManager;

    @Override
    public void saveFromDocx(String relicCode, Integer fileType, String layerName, MultipartFile file) {
        if (relicCode == null || relicCode.trim().isEmpty() || fileType == null || file == null || file.isEmpty()) {
            return;
        }
        PotteryDocxSignatureReader.Signature sig;
        try {
            sig = PotteryDocxSignatureReader.extract(file.getBytes());
        } catch (Exception e) {
            // 签名提取为附加信息，解析失败不阻断统计表导入
            return;
        }
        if (sig == null || !sig.hasAny()) {
            return;
        }
        RelicStatSignatureDO d = new RelicStatSignatureDO();
        d.setRelicCode(relicCode.trim());
        d.setFileType(fileType);
        d.setLayerName(layerName == null ? "" : layerName.trim());
        d.setStatistician(sig.statistician);
        d.setFillTime(sig.fillTime);
        d.setReviewer(sig.reviewer);
        relicStatSignatureManager.saveOrUpdate(d);
    }

    @Override
    public RelicStatSignatureDO get(String relicCode, Integer fileType, String layerName) {
        return relicStatSignatureManager.selectByKey(relicCode, fileType, layerName);
    }

}
