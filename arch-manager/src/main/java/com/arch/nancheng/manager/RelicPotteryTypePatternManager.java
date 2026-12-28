package com.arch.nancheng.manager;

import com.arch.nancheng.domain.relic.RelicPotteryTypePatternVO;

import java.util.List;

/**
 * 陶片器型统计表 —— 器形行清单 Manager 接口
 * <p>
 * 陶片器型统计表的「行集合与行序」由本 Manager 管理：
 * 行清单是唯一真相，剪贴板导入时按剪贴板中器形的出现顺序自动写入，
 * 不再由固定字典表或固定 Word 模板行决定。
 * </p>
 */
public interface RelicPotteryTypePatternManager {

    /**
     * 查询某遗迹下的器形行清单（按行序升序）
     *
     * @param relicCode 遗迹编号
     * @return 器形行清单 VO 列表
     */
    List<RelicPotteryTypePatternVO> selectByRelicCodeAndLayer(String relicCode, String layerName);

    /**
     * 按剪贴板中的器形顺序重建某遗迹的行清单
     * <p>先清空该遗迹的旧行清单，再按传入顺序逐条写入。</p>
     *
     * @param relicCode    遗迹编号
     * @param patternNames 器形名称列表（顺序即行序）
     * @return 写入的行数
     */
    int rebuildByPatternNames(String relicCode, String layerName, List<String> patternNames);

    /**
     * 删除某遗迹下的一个器形行
     *
     * @param relicCode   遗迹编号
     * @param patternName 器形名称
     * @return 受影响行数
     */
    int deletePattern(String relicCode, String layerName, String patternName);

    /** 删除遗迹时物理清空该遗迹全部器形行清单（跨层位） */
    int deleteByRelicCode(String relicCode);

}
