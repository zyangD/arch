package com.arch.nancheng.manager;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalDO;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalVO;
import java.util.List;

public interface RelicBoneAppraisalManager {
    List<RelicBoneAppraisalVO> selectByRelicCode(String relicCode);
    List<RelicBoneAppraisalVO> selectPage(String relicCode, int offset, int limit);
    int countByRelicCode(String relicCode);
    void save(RelicBoneAppraisalDO d);
    int upsertBatch(List<RelicBoneAppraisalDO> list);
    int deleteByRelicCode(String relicCode);
    int deleteByDbId(String dbId);
    String getRelicCodeByDbId(String dbId);
}
