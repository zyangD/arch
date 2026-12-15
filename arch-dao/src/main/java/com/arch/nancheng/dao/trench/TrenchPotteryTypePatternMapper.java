package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchPotteryTypePatternDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 陶片器型统计表 —— 器形行清单 Mapper
 */
@Mapper
public interface TrenchPotteryTypePatternMapper extends BaseMapper<TrenchPotteryTypePatternDO> {

    /**
     * 按遗迹编号查询器形行清单（按行序升序）
     *
     * @param trenchCode 遗迹编号
     * @return 器形行清单列表
     */
    List<TrenchPotteryTypePatternDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);

    /**
     * 按遗迹编号删除全部器形行清单
     * <p>用于批量导入后按剪贴板顺序重建行清单。</p>
     *
     * @param trenchCode 遗迹编号
     * @return 受影响行数
     */
    int deleteByTrenchCode(@Param("trenchCode") String trenchCode);

}
