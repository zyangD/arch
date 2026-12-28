package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.RelicBrickTileRowDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 瓦片/砖块统计表行清单 Mapper */
@Mapper
public interface RelicBrickTileRowMapper extends BaseMapper<RelicBrickTileRowDO> {

    List<RelicBrickTileRowDO> selectByRelicCodeAndLayer(@Param("relicCode") String relicCode,
                                                         @Param("layerName") String layerName,
                                                         @Param("statType") Integer statType);

    /** 物理删除某遗迹某层位某类型的全部行清单（replace 模式） */
    int deleteByRelicCodeAndLayer(@Param("relicCode") String relicCode,
                                  @Param("layerName") String layerName,
                                  @Param("statType") Integer statType);

    /** 删除单个行（分组+行标签） */
    int deleteByRow(@Param("relicCode") String relicCode, @Param("layerName") String layerName,
                    @Param("statType") Integer statType, @Param("groupName") String groupName,
                    @Param("rowName") String rowName);

    /** 删除遗迹时物理清空该遗迹全部砖瓦行清单 */
    int deleteByRelicCode(@Param("relicCode") String relicCode);
}
