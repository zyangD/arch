package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchInfoDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 探方信息 Mapper 接口
 * 继承 MyBatis-Plus BaseMapper，同时提供自定义查询方法
 */
public interface TrenchInfoMapper extends BaseMapper<TrenchInfoDO> {

    /**
     * 查询所有探方数据
     *
     * @return 探方信息列表
     */
    List<TrenchInfoDO> selectAll();

    /**
     * 根据可见用户编码集合查询探方数据（本人 + 全部下级）
     *
     * @param visibleCodes 可见用户编码集合
     * @return 探方信息列表
     */
    List<TrenchInfoDO> selectByVisibleCodes(@Param("visibleCodes") List<String> visibleCodes);

    /**
     * 根据探方编号查询探方基本信息
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 探方信息，若探方编号不存在则返回 null
     */
    TrenchInfoDO selectByTrenchCode(@Param("trenchCode") String trenchCode);

    /**
     * 分页查询所有探方数据（排除已删除）
     *
     * @param offset 偏移量，等于 (pageNum - 1) * pageSize
     * @param size   每页数量
     * @return 探方信息列表
     */
    List<TrenchInfoDO> selectAllPaged(@Param("offset") long offset, @Param("size") long size, @Param("visibleCodes") List<String> visibleCodes);

    /**
     * 分页查询探方数据（支持按负责人/探方编号/发掘区号筛选，排除已删除）
     *
     * @param offset        偏移量
     * @param size          每页数量
     * @param visibleCodes  可见用户编码集合
     * @param trenchCode    探方编号（模糊精确匹配）
     * @param areaCode      发掘区号
     * @return 探方信息列表
     */
    List<TrenchInfoDO> selectAllPagedFiltered(@Param("offset") long offset, @Param("size") long size,
                                              @Param("visibleCodes") List<String> visibleCodes,
                                              @Param("trenchCode") String trenchCode,
                                              @Param("areaCode") String areaCode,
                                              @Param("leaderName") String leaderName,
                                              @Param("status") Integer status);

    /**
     * 统计未删除探方数据总条数
     *
     * @param visibleCodes 可见用户编码集合
     * @return 总记录数
     */
    long countAll(@Param("visibleCodes") List<String> visibleCodes);

    /**
     * 统计未删除探方数据总条数（支持按负责人/探方编号/发掘区号筛选）
     *
     * @param visibleCodes 可见用户编码集合
     * @param trenchCode   探方编号
     * @param areaCode     发掘区号
     * @return 总记录数
     */
    long countAllFiltered(@Param("visibleCodes") List<String> visibleCodes,
                          @Param("trenchCode") String trenchCode,
                          @Param("areaCode") String areaCode,
                          @Param("leaderName") String leaderName,
                          @Param("status") Integer status);

    /**
     * 查询所有符合筛选条件的探方数据（无分页，用于导出）
     *
     * @param trenchCode   探方编号
     * @param areaCode     发掘区号
     * @param visibleCodes 可见用户编码集合
     * @return 探方信息列表
     */
    List<TrenchInfoDO> selectFiltered(@Param("trenchCode") String trenchCode,
                                     @Param("areaCode") String areaCode,
                                     @Param("leaderName") String leaderName,
                                     @Param("visibleCodes") List<String> visibleCodes);
}
