package com.arch.nancheng.manager.impl;
import com.arch.nancheng.dao.relic.RelicBoneAppraisalMapper;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalDO;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalVO;
import com.arch.nancheng.manager.RelicBoneAppraisalManager;
import com.arch.nancheng.manager.assembles.RelicBoneAppraisalManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class RelicBoneAppraisalManagerImpl implements RelicBoneAppraisalManager {
    @Autowired private RelicBoneAppraisalMapper mapper;

    @Override public List<RelicBoneAppraisalVO> selectByRelicCode(String relicCode) {
        if (relicCode==null||relicCode.trim().isEmpty()) return Collections.emptyList();
        return mapper.selectByRelicCode(relicCode.trim()).stream().map(RelicBoneAppraisalManagerAssembles::convert).collect(Collectors.toList());
    }
    @Override public List<RelicBoneAppraisalVO> selectPage(String relicCode, int offset, int limit) {
        if (relicCode==null||relicCode.trim().isEmpty()) return Collections.emptyList();
        return mapper.selectPage(relicCode.trim(), offset, limit).stream().map(RelicBoneAppraisalManagerAssembles::convert).collect(Collectors.toList());
    }
    @Override public int countByRelicCode(String relicCode) {
        if (relicCode==null||relicCode.trim().isEmpty()) return 0;
        return mapper.countByRelicCode(relicCode.trim());
    }
    @Override public void save(RelicBoneAppraisalDO d) {
        if (d==null) return;
        Date now=new Date();
        if (d.getDbId()!=null && !d.getDbId().trim().isEmpty()) {
            UpdateWrapper<RelicBoneAppraisalDO> u=new UpdateWrapper<>();
            u.eq("DB_ID", d.getDbId())
             .set("ROW_NO",d.getRowNo()).set("SITE_NAME",d.getSiteName()).set("TRENCH_NO",d.getTrenchNo())
             .set("UNIT_NAME",d.getUnitName()).set("ERA_NAME",d.getEraName()).set("SPECIES",d.getSpecies())
             .set("BONE_NAME",d.getBoneName()).set("QUANTITY",d.getQuantity()).set("WEIGHT_G",d.getWeightG())
             .set("DATA_JSON",d.getDataJson()).set("SORT_NO",d.getSortNo()).set("UPDATE_TIME",now);
            mapper.update(null,u); return;
        }
        d.setCreateTime(now); d.setUpdateTime(now); d.setDeleteFlag(false); mapper.insert(d);
    }
    @Override public int upsertBatch(List<RelicBoneAppraisalDO> list) {
        if (list==null||list.isEmpty()) return 0;
        int n=0; for (RelicBoneAppraisalDO d:list){ save(d); n++; } return n;
    }
    @Override public int deleteByRelicCode(String relicCode) {
        if (relicCode==null||relicCode.trim().isEmpty()) return 0;
        return mapper.deleteByRelicCode(relicCode.trim());
    }
    @Override public int deleteByDbId(String dbId) {
        if (dbId==null||dbId.trim().isEmpty()) return 0;
        return mapper.deleteById(dbId.trim());
    }
    @Override public String getRelicCodeByDbId(String dbId) {
        if (dbId==null||dbId.trim().isEmpty()) return null;
        QueryWrapper<RelicBoneAppraisalDO> q=new QueryWrapper<>(); q.select("RELIC_CODE").eq("DB_ID",dbId.trim());
        RelicBoneAppraisalDO d=mapper.selectOne(q); return d==null?null:d.getRelicCode();
    }
}
