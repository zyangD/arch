package com.arch.nancheng.manager;

import com.arch.nancheng.domain.relic.RelicArtifactDO;
import com.arch.nancheng.domain.relic.RelicArtifactVO;
import java.util.List;

/** 出土器物登记表 Manager */
public interface RelicArtifactManager {
    List<RelicArtifactVO> selectByRelicCode(String relicCode);
    List<RelicArtifactVO> selectPage(String relicCode, int offset, int limit);
    int countByRelicCode(String relicCode);
    void save(RelicArtifactDO d);
    int upsertBatch(List<RelicArtifactDO> list);
    int deleteByRelicCode(String relicCode);
    int deleteByDbId(String dbId);
    String getRelicCodeByDbId(String dbId);
}
