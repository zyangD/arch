package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchArtifactDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 出土器物登记表 Mapper */
public interface TrenchArtifactMapper extends BaseMapper<TrenchArtifactDO> {

    List<TrenchArtifactDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);

    /** 分页查询（按 sort_no、item_no 排序） */
    List<TrenchArtifactDO> selectPage(@Param("trenchCode") String trenchCode,
                                     @Param("offset") int offset,
                                     @Param("limit") int limit);

    int countByTrenchCode(@Param("trenchCode") String trenchCode);

    int deleteByTrenchCode(@Param("trenchCode") String trenchCode);
}
