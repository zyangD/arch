package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchPhotographRegisterDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TrenchPhotographRegisterMapper extends BaseMapper<TrenchPhotographRegisterDO> {

    /**
     * 根据探方编号查询摄影登记表数据
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 摄影登记表信息列表
     */
    List<TrenchPhotographRegisterDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);
}
