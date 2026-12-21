package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.RelicPotteryWeightDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 陶片重量统计表 Mapper
 */
@Mapper
public interface RelicPotteryWeightMapper extends BaseMapper<RelicPotteryWeightDO> {

    /**
     * 按遗迹编号查询全部未删除的重量统计记录
     *
     * @param relicCode 遗迹编号，如 H06
     * @return 重量统计记录列表
     */
    List<RelicPotteryWeightDO> selectByRelicCode(@Param("relicCode") String relicCode);

    /** 查询某遗迹已录入的全部层位（去重，升序），供层位下拉使用 */
    List<String> selectLayers(@Param("relicCode") String relicCode);

    /**
     * 按遗迹编号与层位查询未删除的重量统计记录
     *
     * @param relicCode 遗迹编号
     * @param layerName 层位，空字符串表示未分层
     * @return 重量统计记录列表
     */
    List<RelicPotteryWeightDO> selectByRelicCodeAndLayer(@Param("relicCode") String relicCode,
                                                          @Param("layerName") String layerName);

    /**
     * 逻辑删除某遗迹某层位下的全部重量统计记录
     * <p>用于批量导入的 replace 模式：先清空再写入。</p>
     *
     * @param relicCode 遗迹编号
     * @param layerName 层位，空字符串表示未分层
     * @return 受影响行数
     */
    int deleteByRelicCodeAndLayer(@Param("relicCode") String relicCode,
                                   @Param("layerName") String layerName);

    /**
     * 按遗迹编号删除其全部重量统计记录（跨层位，整表清空）
     * <p>用于批量导入的 replace 模式：导入新文件前先把该遗迹此表的旧数据全部删除，
     * 只保留最终那一份，不做历史保留。</p>
     *
     * @param relicCode 遗迹编号
     * @return 受影响行数
     */
    int deleteByRelicCode(@Param("relicCode") String relicCode);

    /**
     * 按遗迹编号与纹饰名称删除该纹饰的全部重量记录（跨层位）
     * <p>用于「删除纹饰行」：行清单删除后，其残留数据也须一并清掉，
     * 否则该纹饰会因「数据中存在但行清单中没有」被重新补回矩阵。</p>
     *
     * @param relicCode   遗迹编号
     * @param patternName 纹饰名称
     * @return 受影响行数
     */
    int deleteByRelicCodeAndPattern(@Param("relicCode") String relicCode,
                                     @Param("layerName") String layerName,
                                     @Param("patternName") String patternName);

}
