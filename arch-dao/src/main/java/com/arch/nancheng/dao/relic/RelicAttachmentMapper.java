package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.RelicAttachmentDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 遗迹附件 Mapper 接口
 * 继承 MyBatis-Plus BaseMapper，同时提供按遗迹编号查询附件的自定义方法
 */
@Mapper
public interface RelicAttachmentMapper extends BaseMapper<RelicAttachmentDO> {

    /**
     * 根据遗迹编号查询附件数据（排除已删除）
     *
     * @param relicCode 遗迹编号，如 H01
     * @return 遗迹附件信息列表
     */
    List<RelicAttachmentDO> selectByRelicCode(@Param("relicCode") String relicCode);

    /**
     * 查询全部符合条件的遗迹附件（排除已删除）
     * <p>通过 RELIC_CODE 关联 relic_info 取得遗迹名称与年代，再关联 trench_info 取得负责人编号，
     * 以支持按遗迹名称 / 年代 / 遗迹编号检索及按可见用户编码集合隔离数据。</p>
     *
     * @param relicName     遗迹名称（模糊检索，可空）
     * @param era           年代（模糊检索，可空）
     * @param relicCode     遗迹编号（模糊检索，可空）
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级；非空时仅返回可见集合名下探方所属遗迹的附件）
     * @return 遗迹附件信息列表
     */
    List<RelicAttachmentDO> selectAllAttachments(@Param("relicName") String relicName,
                                                 @Param("era") String era,
                                                 @Param("relicCode") String relicCode,
                                                 @Param("leaderName") String leaderName,
                                                 @Param("trenchCode") String trenchCode,
                                                 @Param("visibleCodes") List<String> visibleCodes);
}
