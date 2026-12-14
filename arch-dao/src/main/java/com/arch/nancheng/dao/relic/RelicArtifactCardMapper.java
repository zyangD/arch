package com.arch.nancheng.dao.relic;
import com.arch.nancheng.domain.relic.RelicArtifactCardDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface RelicArtifactCardMapper extends BaseMapper<RelicArtifactCardDO> {
    List<RelicArtifactCardDO> selectByRelicCode(@Param("relicCode") String relicCode);
    List<RelicArtifactCardDO> selectPage(@Param("relicCode") String relicCode, @Param("offset") int offset, @Param("limit") int limit);
    int countByRelicCode(@Param("relicCode") String relicCode);
    int deleteByRelicCode(@Param("relicCode") String relicCode);
}
