package com.arch.nancheng.dao.stratum;

import com.arch.nancheng.domain.stratum.StratumInfoDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 地层信息 Mapper 接口
 * 继承 MyBatis-Plus BaseMapper，同时提供自定义分页查询方法。
 */
public interface StratumInfoMapper extends BaseMapper<StratumInfoDO> {

    /**
     * 分页查询地层数据（排除已删除），LEFT JOIN 探方带出工作区域与负责人。
     *
     * @param offset       偏移量，等于 (pageNum - 1) * pageSize
     * @param size         每页数量
     * @param visibleCodes 可见用户编码集合，为空时不按负责人过滤
     * @param trenchCode   探方编号（模糊检索，可空）
     * @param stratumNo    地层序号（模糊检索，可空）
     * @param era          年代（模糊检索，可空）
     * @param leaderName   负责人姓名（模糊检索，可空）
     * @return 地层信息列表（含派生字段 areaCode / leaderName / leaderCode）
     */
    List<StratumInfoDO> selectAllPaged(@Param("offset") long offset, @Param("size") long size,
                                       @Param("visibleCodes") List<String> visibleCodes,
                                       @Param("trenchCode") String trenchCode,
                                       @Param("stratumNo") String stratumNo,
                                       @Param("era") String era,
                                       @Param("leaderName") String leaderName);

    /**
     * 统计未删除地层数据总条数，过滤条件与 {@link #selectAllPaged} 一致。
     */
    long countAll(@Param("visibleCodes") List<String> visibleCodes,
                  @Param("trenchCode") String trenchCode,
                  @Param("stratumNo") String stratumNo,
                  @Param("era") String era,
                  @Param("leaderName") String leaderName);

    /**
     * 按主键查询未删除地层记录（含派生字段），供编辑回填。
     */
    StratumInfoDO selectByDbId(@Param("dbId") String dbId);

    /**
     * 按主键查询探方编号（供权限校验使用）。
     */
    String selectTrenchCodeByDbId(@Param("dbId") String dbId);
}
