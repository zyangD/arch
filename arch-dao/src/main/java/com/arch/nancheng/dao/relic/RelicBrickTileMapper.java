package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.RelicBrickTileDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 瓦片/砖块统计表 Mapper */
@Mapper
public interface RelicBrickTileMapper extends BaseMapper<RelicBrickTileDO> {

    List<RelicBrickTileDO> selectByRelicCodeAndLayer(@Param("relicCode") String relicCode,
                                                       @Param("layerName") String layerName,
                                                       @Param("statType") Integer statType);

    /** 查询某遗迹某类型已录入的层位（去重升序） */
    List<String> selectLayers(@Param("relicCode") String relicCode, @Param("statType") Integer statType);

    /** 物理删除：唯一键不含 DELETE_FLAG，避免逻辑删除占用唯一键 */
    int deleteByRelicCodeAndLayer(@Param("relicCode") String relicCode,
                                  @Param("layerName") String layerName,
                                  @Param("statType") Integer statType);

    /** 删除某一行（分组+行标签）的数据 */
    int deleteByRow(@Param("relicCode") String relicCode, @Param("layerName") String layerName,
                    @Param("statType") Integer statType, @Param("groupName") String groupName,
                    @Param("rowName") String rowName);

    /** 按记录主键反查遗迹编号（权限校验用） */
    RelicBrickTileDO selectByIdIncludeDeleted(@Param("dbId") String dbId);

    /** 删除遗迹时物理清空该遗迹全部砖瓦单元格数据 */
    int deleteByRelicCode(@Param("relicCode") String relicCode);
}
