package com.arch.nancheng.dao.relic;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface RelicBoneAppraisalMapper extends BaseMapper<RelicBoneAppraisalDO> {
    List<RelicBoneAppraisalDO> selectByRelicCode(@Param("relicCode") String relicCode);
    List<RelicBoneAppraisalDO> selectPage(@Param("relicCode") String relicCode, @Param("offset") int offset, @Param("limit") int limit);
    int countByRelicCode(@Param("relicCode") String relicCode);
    int deleteByRelicCode(@Param("relicCode") String relicCode);
}
