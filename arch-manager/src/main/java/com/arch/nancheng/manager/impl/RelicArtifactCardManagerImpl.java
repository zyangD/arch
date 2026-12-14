package com.arch.nancheng.manager.impl;
import com.arch.nancheng.dao.relic.RelicArtifactCardMapper;
import com.arch.nancheng.domain.relic.RelicArtifactCardDO;
import com.arch.nancheng.domain.relic.RelicArtifactCardVO;
import com.arch.nancheng.manager.RelicArtifactCardManager;
import com.arch.nancheng.manager.assembles.RelicArtifactCardManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class RelicArtifactCardManagerImpl implements RelicArtifactCardManager {
    @Autowired private RelicArtifactCardMapper mapper;

    @Override public List<RelicArtifactCardVO> selectByRelicCode(String relicCode) {
        if (relicCode==null||relicCode.trim().isEmpty()) return Collections.emptyList();
        return mapper.selectByRelicCode(relicCode.trim()).stream().map(RelicArtifactCardManagerAssembles::convert).collect(Collectors.toList());
    }
    @Override public List<RelicArtifactCardVO> selectPage(String relicCode, int offset, int limit) {
        if (relicCode==null||relicCode.trim().isEmpty()) return Collections.emptyList();
        return mapper.selectPage(relicCode.trim(), offset, limit).stream().map(RelicArtifactCardManagerAssembles::convert).collect(Collectors.toList());
    }
    @Override public int countByRelicCode(String relicCode) {
        if (relicCode==null||relicCode.trim().isEmpty()) return 0;
        return mapper.countByRelicCode(relicCode.trim());
    }
    @Override public void save(RelicArtifactCardDO d) {
        if (d==null) return;
        Date now=new Date();
        if (d.getDbId()!=null && !d.getDbId().trim().isEmpty()) {
            UpdateWrapper<RelicArtifactCardDO> u=new UpdateWrapper<>();
            u.eq("DB_ID", d.getDbId())
                    .set("REG_NO", d.getRegNo())
                    .set("ITEM_NAME", d.getItemName())
                    .set("ITEM_CODE", d.getItemCode())
                    .set("RECORDER", d.getRecorder())
                    .set("UNIT_NAME", d.getUnitName())
                    .set("ERA_NAME", d.getEraName())
                    .set("MOUTH_INNER_D", d.getMouthInnerD())
                    .set("MOUTH_OUTER_D", d.getMouthOuterD())
                    .set("BASE_INNER_D", d.getBaseInnerD())
                    .set("BASE_OUTER_D", d.getBaseOuterD())
                    .set("MAX_BELLY_D", d.getMaxBellyD())
                    .set("MAX_BELLY_H", d.getMaxBellyH())
                    .set("TOTAL_HEIGHT", d.getTotalHeight())
                    .set("OTHER_SIZE", d.getOtherSize())
                    .set("POTTERY_TYPE", d.getPotteryType())
                    .set("DESCRIPTION", d.getDescription())
                    .set("MAKING_TRACE", d.getMakingTrace())
                    .set("USE_TRACE", d.getUseTrace())
                    .set("OTHER", d.getOther())
                    .set("EXCAV_YEAR", d.getExcavYear())
                    .set("TRENCH_NO", d.getTrenchNo())
                    .set("SORT_NO",d.getSortNo()).set("UPDATE_TIME",now);
            mapper.update(null,u); return;
        }
        d.setCreateTime(now); d.setUpdateTime(now); d.setDeleteFlag(false); mapper.insert(d);
    }
    @Override public int upsertBatch(List<RelicArtifactCardDO> list) {
        if (list==null||list.isEmpty()) return 0;
        int n=0; for (RelicArtifactCardDO d:list){ save(d); n++; } return n;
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
        QueryWrapper<RelicArtifactCardDO> q=new QueryWrapper<>(); q.select("RELIC_CODE").eq("DB_ID",dbId.trim());
        RelicArtifactCardDO d=mapper.selectOne(q); return d==null?null:d.getRelicCode();
    }
}
