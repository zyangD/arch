package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchAttachmentDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TrenchAttachmentMapper extends BaseMapper<TrenchAttachmentDO> {

    /**
     * 根据探方编号查询附件数据
     *
     * @param trenchCode 探方编号，如 NC_001
     * @return 探方附件信息列表
     */
    List<TrenchAttachmentDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);

    /**
     * 查询符合条件的全部探方附件（支持按探方编号/发掘区号/负责人筛选，排除已删除）
     * <p>通过 LEFT JOIN trench_info 关联负责人与发掘区号，按 visibleCodes（本人 + 全部下级）隔离。</p>
     *
     * @param trenchCode   探方编号（可空）
     * @param areaCode     发掘区号（可空）
     * @param visibleCodes 可见用户编码集合（可空；非空时仅查可见集合名下，用于角色隔离）
     * @return 探方附件信息列表
     */
    List<TrenchAttachmentDO> selectAllAttachments(@Param("trenchCode") String trenchCode,
                                                 @Param("areaCode") String areaCode,
                                                 @Param("leaderName") String leaderName,
                                                 @Param("visibleCodes") List<String> visibleCodes);
}
