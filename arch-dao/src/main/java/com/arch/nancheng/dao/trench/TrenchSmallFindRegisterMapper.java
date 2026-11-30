package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchSmallFindRegisterDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TrenchSmallFindRegisterMapper extends BaseMapper<TrenchSmallFindRegisterDO> {

    /**
     * 根据探方编号查询小件出土登记表数据
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 小件出土登记表信息列表
     */
    List<TrenchSmallFindRegisterDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);
}
