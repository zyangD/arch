package com.arch.nancheng.manager.assembles;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalDO;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalVO;
import org.springframework.stereotype.Component;

@Component
public class RelicBoneAppraisalManagerAssembles {
    public static RelicBoneAppraisalVO convert(RelicBoneAppraisalDO d) {
        if (d==null) return null;
        RelicBoneAppraisalVO v=new RelicBoneAppraisalVO();
        v.setDbId(d.getDbId()); v.setRelicCode(d.getRelicCode()); v.setRowNo(d.getRowNo());
        v.setSiteName(d.getSiteName()); v.setTrenchNo(d.getTrenchNo()); v.setUnitName(d.getUnitName());
        v.setEraName(d.getEraName()); v.setSpecies(d.getSpecies()); v.setBoneName(d.getBoneName());
        v.setQuantity(d.getQuantity()); v.setWeightG(d.getWeightG()); v.setDataJson(d.getDataJson());
        v.setSortNo(d.getSortNo()); v.setCreateTime(d.getCreateTime()); v.setUpdateTime(d.getUpdateTime());
        return v;
    }
    public static RelicBoneAppraisalDO convert(RelicBoneAppraisalVO v) {
        if (v==null) return null;
        RelicBoneAppraisalDO d=new RelicBoneAppraisalDO();
        d.setDbId(v.getDbId()); d.setRelicCode(v.getRelicCode()); d.setRowNo(v.getRowNo());
        d.setSiteName(v.getSiteName()); d.setTrenchNo(v.getTrenchNo()); d.setUnitName(v.getUnitName());
        d.setEraName(v.getEraName()); d.setSpecies(v.getSpecies()); d.setBoneName(v.getBoneName());
        d.setQuantity(v.getQuantity()); d.setWeightG(v.getWeightG()); d.setDataJson(v.getDataJson());
        d.setSortNo(v.getSortNo());
        return d;
    }
}
