package com.arch.nancheng.manager;

import com.arch.nancheng.domain.relic.RelicPotteryWeightDO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightVO;

import java.util.List;

/**
 * 陶片重量统计表 Manager 接口
 * <p>
 * 处于 dao 层与 service 层之间，负责组合、编排 dao 层的基础数据访问能力，
 * 供上层 service 调用。
 * </p>
 */
public interface RelicPotteryWeightManager {

    /**
     * 按遗迹编号查询全部未删除的重量统计记录
     *
     * @param relicCode 遗迹编号
     * @return 重量统计 VO 列表
     */
    List<RelicPotteryWeightVO> selectByRelicCode(String relicCode);

    /** 查询某遗迹已录入的全部层位（去重，升序） */
    List<String> selectLayers(String relicCode);

    /**
     * 按遗迹编号与层位查询未删除的重量统计记录
     *
     * @param relicCode 遗迹编号
     * @param layerName 层位，空字符串表示未分层
     * @return 重量统计 VO 列表
     */
    List<RelicPotteryWeightVO> selectByRelicCodeAndLayer(String relicCode, String layerName);

    /**
     * 保存单格重量数据
     * <p>dbId 为空走新增，非空走按主键更新。</p>
     *
     * @param relicPotteryWeightDO 重量统计 DO
     */
    void saveRelicPotteryWeight(RelicPotteryWeightDO relicPotteryWeightDO);

    /**
     * 按业务唯一键覆盖写入单格重量数据
     * <p>唯一键为 {@code (RELIC_CODE, LAYER_NAME, TEXTURE_TYPE, COLOR_TYPE, BODY_COLOR, PATTERN_NAME)}。
     * 命中已有记录则更新重量与备注，未命中则插入新记录，
     * 保证同一格重复录入不会产生脏重复行。</p>
     *
     * @param relicPotteryWeightDO 重量统计 DO
     * @return 受影响行数
     */
    int upsertByBusinessKey(RelicPotteryWeightDO relicPotteryWeightDO);

    /**
     * 批量覆盖写入重量数据（同一事务内逐条 upsert）
     *
     * @param list 待写入的重量统计 DO 列表
     * @return 实际写入（新增+更新）的记录数
     */
    int upsertBatch(List<RelicPotteryWeightDO> list);

    /**
     * 逻辑删除某遗迹某层位下的全部重量统计记录
     * <p>用于批量导入的 replace 模式：先清空再写入。</p>
     *
     * @param relicCode 遗迹编号
     * @param layerName 层位，空字符串表示未分层
     * @return 受影响行数
     */
    int deleteByRelicCodeAndLayer(String relicCode, String layerName);

    /**
     * 按遗迹编号删除其全部重量统计记录（跨层位，整表清空）
     * <p>用于批量导入的 replace 模式：导入新文件前把旧数据全部删掉，只保留最终那一份。</p>
     *
     * @param relicCode 遗迹编号
     * @return 受影响行数
     */
    int deleteByRelicCode(String relicCode);

    /**
     * 按遗迹编号与纹饰名称删除该纹饰的全部重量记录（跨层位）
     * <p>用于「删除纹饰行」：行清单删除后残留数据一并清掉，
     * 否则该纹饰会因「数据中存在但行清单中没有」被重新补回矩阵。</p>
     *
     * @param relicCode   遗迹编号
     * @param patternName 纹饰名称
     * @return 受影响行数
     */
    int deleteByRelicCodeAndPattern(String relicCode, String layerName, String patternName);

    /**
     * 按主键逻辑删除单条重量统计记录
     *
     * @param dbId 主键
     * @return 受影响行数
     */
    int deleteByDbId(String dbId);

    /**
     * 按重量记录主键反查其所属遗迹编号
     * <p>供删除操作做权限判定（需先定位遗迹再做归属与状态校验）。</p>
     *
     * @param dbId 重量记录主键
     * @return 遗迹编号；记录不存在时返回 null
     */
    String getRelicCodeByDbId(String dbId);

}
