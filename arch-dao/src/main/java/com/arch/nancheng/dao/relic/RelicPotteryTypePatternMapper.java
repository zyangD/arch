package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.RelicPotteryTypePatternDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 陶片器型统计表 —— 器形行清单 Mapper
 */
@Mapper
public interface RelicPotteryTypePatternMapper extends BaseMapper<RelicPotteryTypePatternDO> {

    /**
     * 按遗迹编号查询器形行清单（按行序升序）
     *
     * @param relicCode 遗迹编号
     * @return 器形行清单列表
     */
    List<RelicPotteryTypePatternDO> selectByRelicCodeAndLayer(@Param("relicCode") String relicCode,
                                                              @Param("layerName") String layerName);

    /**
     * 按遗迹编号删除全部器形行清单
     * <p>用于批量导入后按剪贴板顺序重建行清单。</p>
     *
     * @param relicCode 遗迹编号
     * @return 受影响行数
     */
    int deleteByRelicCodeAndLayer(@Param("relicCode") String relicCode,
                                  @Param("layerName") String layerName);

    /** 删除遗迹时物理清空该遗迹全部器形行清单（跨层位） */
    int deleteByRelicCode(@Param("relicCode") String relicCode);

}
