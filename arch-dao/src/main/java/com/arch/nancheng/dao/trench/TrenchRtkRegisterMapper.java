package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchRtkRegisterDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TrenchRtkRegisterMapper extends BaseMapper<TrenchRtkRegisterDO> {

    /**
     * 根据探方编号查询 RTK 打点登记数据
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return RTK 打点登记信息列表
     */
    List<TrenchRtkRegisterDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);
}
