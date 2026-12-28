package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.RelicStatSignatureDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 遗迹统计表导入签名信息 Mapper
 */
@Mapper
public interface RelicStatSignatureMapper extends BaseMapper<RelicStatSignatureDO> {

    /** 按 (遗迹编号, 文件类型, 层位) 查询签名记录 */
    RelicStatSignatureDO selectByKey(@Param("relicCode") String relicCode,
                                     @Param("fileType") Integer fileType,
                                     @Param("layerName") String layerName);

    /** 删除遗迹时物理清空该遗迹全部签名记录（跨类型、跨层位） */
    int deleteByRelicCode(@Param("relicCode") String relicCode);

}
