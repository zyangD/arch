package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.RelicEraCount;
import com.arch.nancheng.domain.relic.RelicInfoDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 遗迹信息 Mapper 接口
 * 继承 MyBatis-Plus BaseMapper，同时提供自定义分页查询方法
 */
public interface RelicInfoMapper extends BaseMapper<RelicInfoDO> {

    /**
     * 分页查询所有遗迹数据（排除已删除）
     * <p>通过 LEFT JOIN trench_info 一并取出关联探方的工作区域（AREA_CODE）与负责人姓名（LEADER_NAME）。
     * 支持按遗迹名称 / 年代 / 遗迹编号模糊检索（条件为空时忽略）。</p>
     *
     * @param offset     偏移量，等于 (pageNum - 1) * pageSize
     * @param size       每页数量
     * @param leaderCode 负责人编号（非空时仅统计该负责人名下探方所属的遗迹）
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @return 遗迹信息列表（含派生字段 areaCode / leaderCode）
     */
    List<RelicInfoDO> selectAllPaged(@Param("offset") long offset, @Param("size") long size,
                                     @Param("visibleCodes") List<String> visibleCodes,
                                     @Param("relicName") String relicName,
                                     @Param("era") String era,
                                     @Param("relicCode") String relicCode,
                                     @Param("leaderName") String leaderName,
                                     @Param("trenchCode") String trenchCode,
                                     @Param("status") Integer status);

    /**
     * 统计未删除遗迹数据总条数
     * <p>过滤条件与 {@link #selectAllPaged} 保持一致。</p>
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级）
     * @param relicName   遗迹名称（模糊检索，可空）
     * @param era         年代（模糊检索，可空）
     * @param relicCode   遗迹编号（模糊检索，可空）
     * @param status      审批状态（可空）
     * @return 总记录数
     */
    long countAll(@Param("visibleCodes") List<String> visibleCodes,
                  @Param("relicName") String relicName,
                  @Param("era") String era,
                  @Param("relicCode") String relicCode,
                  @Param("leaderName") String leaderName,
                  @Param("trenchCode") String trenchCode,
                  @Param("status") Integer status);

    /**
     * 查询全部符合条件的遗迹数据（无分页，用于导出）
     * <p>过滤条件与 {@link #selectAllPaged} 保持一致，仅去掉分页。</p>
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级）
     * @param relicName    遗迹名称（模糊检索，可空）
     * @param era          年代（模糊检索，可空）
     * @param relicCode    遗迹编号（模糊检索，可空）
     * @return 遗迹信息列表（含派生字段 areaCode / leaderName）
     */
    List<RelicInfoDO> selectFiltered(@Param("visibleCodes") List<String> visibleCodes,
                                    @Param("relicName") String relicName,
                                    @Param("era") String era,
                                    @Param("relicCode") String relicCode,
                                    @Param("leaderName") String leaderName,
                                    @Param("trenchCode") String trenchCode);

    /**
     * 根据遗迹编号查询未删除的遗迹记录
     * <p>用于新增/修改前的编号唯一性校验（uk_relic_code 唯一键的前置友好提示）。</p>
     *
     * @param relicCode 遗迹编号
     * @return 对应遗迹记录，不存在则返回 null
     */
    RelicInfoDO selectByRelicCode(@Param("relicCode") String relicCode);

    /**
     * 根据主键查询未删除的遗迹记录
     * <p>通过 LEFT JOIN trench_info 一并取出关联探方的工作区域（AREA_CODE）与负责人姓名（LEADER_NAME），
     * 供遗迹编辑页按主键加载详情使用。</p>
     *
     * @param dbId 主键
     * @return 对应遗迹记录（含派生字段 areaCode / leaderName），不存在则返回 null
     */
    RelicInfoDO selectByDbId(@Param("dbId") String dbId);

    /**
     * 按年代（ERA）分组统计未删除遗迹的数量构成
     * <p>年代为空（NULL）的记录统一聚合为"未填年代"，便于扇形图展示完整构成。</p>
     *
     * @return 年代与对应数量的列表（按数量降序）
     */
    List<RelicEraCount> selectEraComposition();
}
