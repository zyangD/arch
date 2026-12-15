package com.arch.nancheng.manager;

import com.arch.nancheng.domain.trench.TrenchArtifactDO;
import com.arch.nancheng.domain.trench.TrenchArtifactVO;
import java.util.List;

/** 出土器物登记表 Manager */
public interface TrenchArtifactManager {
    List<TrenchArtifactVO> selectByTrenchCode(String trenchCode);
    List<TrenchArtifactVO> selectPage(String trenchCode, int offset, int limit);
    int countByTrenchCode(String trenchCode);
    void save(TrenchArtifactDO d);
    int upsertBatch(List<TrenchArtifactDO> list);
    int deleteByTrenchCode(String trenchCode);
    int deleteByDbId(String dbId);
    String getTrenchCodeByDbId(String dbId);
}
