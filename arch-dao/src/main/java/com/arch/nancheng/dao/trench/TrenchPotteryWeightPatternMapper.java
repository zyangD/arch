package com.arch.nancheng.dao.trench;

import com.arch.nancheng.domain.trench.TrenchPotteryWeightPatternDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 陶片重量统计表 —— 纹饰行清单 Mapper
 */
@Mapper
public interface TrenchPotteryWeightPatternMapper extends BaseMapper<TrenchPotteryWeightPatternDO> {

    /**
     * 按遗迹编号查询纹饰行清单（按行序升序）
     *
     * @param trenchCode 遗迹编号
     * @return 纹饰行清单列表
     */
    List<TrenchPotteryWeightPatternDO> selectByTrenchCode(@Param("trenchCode") String trenchCode);

    /**
     * 按遗迹编号删除全部纹饰行清单
     * <p>用于批量导入后按剪贴板顺序重建行清单。</p>
     *
     * @param trenchCode 遗迹编号
     * @return 受影响行数
     */
    int deleteByTrenchCode(@Param("trenchCode") String trenchCode);

}
