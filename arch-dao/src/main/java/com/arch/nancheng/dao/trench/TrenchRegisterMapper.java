package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchRegisterDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface TrenchRegisterMapper extends BaseMapper<TrenchRegisterDO> {

    /**
     * 根据探方编号查询登记数据
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 探方登记信息列表
     */
    List<TrenchRegisterDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);

    /**
     * 按登记类型(REG_TYPE)分组统计"探方登记表"未删除记录数，供数据总览扇形图按类型拆分使用。
     * <p>返回结果每行含 {@code regType}(类型值) 与 {@code cnt}(记录数) 两个字段，
     * 类型取值：1=陶片, 2=石块, 3=人骨, 4=兽骨, 5=土样, 6=炭粒, 7=植硅石。</p>
     *
     * @return 分组统计结果（regType → cnt）
     */
    @Select("SELECT REG_TYPE AS regType, COUNT(*) AS cnt FROM trench_register WHERE DELETE_FLAG = 0 GROUP BY REG_TYPE")
    List<Map<String, Object>> countByRegType();
}
