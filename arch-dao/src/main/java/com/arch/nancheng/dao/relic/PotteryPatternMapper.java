package com.arch.nancheng.dao.relic;

import com.arch.nancheng.domain.relic.PotteryPatternDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 陶片纹饰字典 Mapper
 */
@Mapper
public interface PotteryPatternMapper extends BaseMapper<PotteryPatternDO> {

    /**
     * 查询全部未删除的纹饰字典项（按排序号升序）
     *
     * @return 纹饰字典列表
     */
    List<PotteryPatternDO> selectAllOrdered();

    /**
     * 按纹饰名称查询未删除的字典项
     *
     * @param patternName 纹饰名称
     * @return 对应字典项，不存在则返回 null
     */
    PotteryPatternDO selectByPatternName(@Param("patternName") String patternName);

}
