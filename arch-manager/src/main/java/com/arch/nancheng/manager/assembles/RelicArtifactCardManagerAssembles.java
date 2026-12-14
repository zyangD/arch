package com.arch.nancheng.manager.assembles;
import com.arch.nancheng.domain.relic.RelicArtifactCardDO;
import com.arch.nancheng.domain.relic.RelicArtifactCardVO;
import org.springframework.stereotype.Component;

@Component
public class RelicArtifactCardManagerAssembles {
    public static RelicArtifactCardVO convert(RelicArtifactCardDO d) {
        if (d==null) return null;
        RelicArtifactCardVO v=new RelicArtifactCardVO();
        v.setDbId(d.getDbId()); v.setRelicCode(d.getRelicCode()); v.setSortNo(d.getSortNo());
        v.setCreateTime(d.getCreateTime()); v.setUpdateTime(d.getUpdateTime());
        v.setRegNo(d.getRegNo());
        v.setItemName(d.getItemName());
        v.setItemCode(d.getItemCode());
        v.setRecorder(d.getRecorder());
        v.setUnitName(d.getUnitName());
        v.setEraName(d.getEraName());
        v.setMouthInnerD(d.getMouthInnerD());
        v.setMouthOuterD(d.getMouthOuterD());
        v.setBaseInnerD(d.getBaseInnerD());
        v.setBaseOuterD(d.getBaseOuterD());
        v.setMaxBellyD(d.getMaxBellyD());
        v.setMaxBellyH(d.getMaxBellyH());
        v.setTotalHeight(d.getTotalHeight());
        v.setOtherSize(d.getOtherSize());
        v.setPotteryType(d.getPotteryType());
        v.setDescription(d.getDescription());
        v.setMakingTrace(d.getMakingTrace());
        v.setUseTrace(d.getUseTrace());
        v.setOther(d.getOther());
        v.setExcavYear(d.getExcavYear());
        v.setTrenchNo(d.getTrenchNo());
        return v;
    }
    public static RelicArtifactCardDO convert(RelicArtifactCardVO v) {
        if (v==null) return null;
        RelicArtifactCardDO d=new RelicArtifactCardDO();
        d.setDbId(v.getDbId()); d.setRelicCode(v.getRelicCode()); d.setSortNo(v.getSortNo());
        d.setRegNo(v.getRegNo());
        d.setItemName(v.getItemName());
        d.setItemCode(v.getItemCode());
        d.setRecorder(v.getRecorder());
        d.setUnitName(v.getUnitName());
        d.setEraName(v.getEraName());
        d.setMouthInnerD(v.getMouthInnerD());
        d.setMouthOuterD(v.getMouthOuterD());
        d.setBaseInnerD(v.getBaseInnerD());
        d.setBaseOuterD(v.getBaseOuterD());
        d.setMaxBellyD(v.getMaxBellyD());
        d.setMaxBellyH(v.getMaxBellyH());
        d.setTotalHeight(v.getTotalHeight());
        d.setOtherSize(v.getOtherSize());
        d.setPotteryType(v.getPotteryType());
        d.setDescription(v.getDescription());
        d.setMakingTrace(v.getMakingTrace());
        d.setUseTrace(v.getUseTrace());
        d.setOther(v.getOther());
        d.setExcavYear(v.getExcavYear());
        d.setTrenchNo(v.getTrenchNo());
        return d;
    }
}
