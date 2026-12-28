package com.arch.nancheng.manager;

import com.arch.nancheng.domain.relic.RelicPotteryWeightPatternVO;

import java.util.List;

/**
 * 陶片重量统计表 —— 纹饰行清单 Manager 接口
 * <p>
 * 陶片重量统计表的「行集合与行序」由本 Manager 管理：
 * 行清单是唯一真相，剪贴板导入时按剪贴板中纹饰的出现顺序自动写入，
 * 不再由固定字典表或固定 Word 模板行决定。
 * </p>
 */
public interface RelicPotteryWeightPatternManager {

    /**
     * 查询某遗迹下的纹饰行清单（按行序升序）
     *
     * @param relicCode 遗迹编号
     * @return 纹饰行清单 VO 列表
     */
    List<RelicPotteryWeightPatternVO> selectByRelicCodeAndLayer(String relicCode, String layerName);

    /**
     * 按剪贴板中的纹饰顺序重建某遗迹的行清单
     * <p>先清空该遗迹的旧行清单，再按传入顺序逐条写入。</p>
     *
     * @param relicCode    遗迹编号
     * @param patternNames 纹饰名称列表（顺序即行序）
     * @return 写入的行数
     */
    int rebuildByPatternNames(String relicCode, String layerName, List<String> patternNames);

    /**
     * 删除某遗迹下的一个纹饰行
     *
     * @param relicCode   遗迹编号
     * @param patternName 纹饰名称
     * @return 受影响行数
     */
    int deletePattern(String relicCode, String layerName, String patternName);

    /** 删除遗迹时物理清空该遗迹全部纹饰行清单（跨层位） */
    int deleteByRelicCode(String relicCode);

}
