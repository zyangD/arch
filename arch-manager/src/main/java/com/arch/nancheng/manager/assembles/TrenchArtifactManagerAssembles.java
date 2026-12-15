package com.arch.nancheng.manager.assembles;

import com.arch.nancheng.domain.trench.TrenchArtifactDO;
import com.arch.nancheng.domain.trench.TrenchArtifactVO;
import org.springframework.stereotype.Component;

/** 出土器物登记表 DO→VO 转换器 */
@Component
public class TrenchArtifactManagerAssembles {
    public static TrenchArtifactVO convert(TrenchArtifactDO d) {
        if (d == null) return null;
        TrenchArtifactVO v = new TrenchArtifactVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setItemNo(d.getItemNo());
        v.setCategory(d.getCategory());
        v.setItemName(d.getItemName());
        v.setQuantity(d.getQuantity());
        v.setCondition(d.getCondition());
        v.setLayerName(d.getLayerName());
        v.setEra(d.getEra());
        v.setInspector(d.getInspector());
        v.setRemark(d.getRemark());
        v.setSortNo(d.getSortNo());
        v.setCreateTime(d.getCreateTime());
        v.setUpdateTime(d.getUpdateTime());
        return v;
    }

    public static TrenchArtifactDO convert(TrenchArtifactVO v) {
        if (v == null) return null;
        TrenchArtifactDO d = new TrenchArtifactDO();
        d.setDbId(v.getDbId());
        d.setTrenchCode(v.getTrenchCode());
        d.setItemNo(v.getItemNo());
        d.setCategory(v.getCategory());
        d.setItemName(v.getItemName());
        d.setQuantity(v.getQuantity());
        d.setCondition(v.getCondition());
        d.setLayerName(v.getLayerName());
        d.setEra(v.getEra());
        d.setInspector(v.getInspector());
        d.setRemark(v.getRemark());
        d.setSortNo(v.getSortNo());
        return d;
    }
}
