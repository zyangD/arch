package com.arch.nancheng.manager;
import com.arch.nancheng.domain.relic.RelicArtifactCardDO;
import com.arch.nancheng.domain.relic.RelicArtifactCardVO;
import java.util.List;

public interface RelicArtifactCardManager {
    List<RelicArtifactCardVO> selectByRelicCode(String relicCode);
    List<RelicArtifactCardVO> selectPage(String relicCode, int offset, int limit);
    int countByRelicCode(String relicCode);
    void save(RelicArtifactCardDO d);
    int upsertBatch(List<RelicArtifactCardDO> list);
    int deleteByRelicCode(String relicCode);
    int deleteByDbId(String dbId);
    String getRelicCodeByDbId(String dbId);
}
