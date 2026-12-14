package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.RelicArtifactDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 出土器物登记表 Mapper */
public interface RelicArtifactMapper extends BaseMapper<RelicArtifactDO> {

    List<RelicArtifactDO> selectByRelicCode(@Param("relicCode") String relicCode);

    /** 分页查询（按 sort_no、item_no 排序） */
    List<RelicArtifactDO> selectPage(@Param("relicCode") String relicCode,
                                     @Param("offset") int offset,
                                     @Param("limit") int limit);

    int countByRelicCode(@Param("relicCode") String relicCode);

    int deleteByRelicCode(@Param("relicCode") String relicCode);
}
