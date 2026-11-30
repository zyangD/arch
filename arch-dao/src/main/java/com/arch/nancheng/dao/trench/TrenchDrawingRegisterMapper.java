package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchDrawingRegisterDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TrenchDrawingRegisterMapper extends BaseMapper<TrenchDrawingRegisterDO> {

    /**
     * 根据探方编号查询绘图登记表数据
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 绘图登记表信息列表
     */
    List<TrenchDrawingRegisterDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);
}
