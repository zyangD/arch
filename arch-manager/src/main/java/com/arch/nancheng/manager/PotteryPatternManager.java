package com.arch.nancheng.manager;

import com.arch.nancheng.domain.relic.PotteryPatternVO;

import java.util.List;

/**
 * 陶片纹饰字典 Manager 接口
 */
public interface PotteryPatternManager {

    /**
     * 查询全部未删除的纹饰字典项（按排序号升序）
     *
     * @return 纹饰字典 VO 列表
     */
    List<PotteryPatternVO> selectAllOrdered();

    /**
     * 按纹饰名称查询未删除的字典项
     *
     * @param patternName 纹饰名称
     * @return 纹饰字典 VO，不存在则返回 null
     */
    PotteryPatternVO selectByPatternName(String patternName);

    /**
     * 若字典中不存在该纹饰则新增（幂等）
     * <p>供 Excel 粘贴导入时自动登记新出现的纹饰，保证字典与实际数据一致。</p>
     *
     * @param patternName 纹饰名称
     * @return 字典项 VO
     */
    PotteryPatternVO ensurePattern(String patternName);

}
