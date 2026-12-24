package com.arch.nancheng.service;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.stratum.StratumInfoDetailVO;
import com.arch.nancheng.domain.stratum.StratumInfoRequestVO;
import com.arch.nancheng.domain.stratum.StratumInfoVO;

import javax.servlet.http.HttpSession;

/**
 * 地层信息 Service 接口
 */
public interface StratumInfoService {

    /**
     * 分页查询地层数据（按当前用户可见探方隔离）
     */
    PageResult<StratumInfoVO> selectAllPaged(long pageNum, long pageSize, HttpSession session,
                                             String trenchCode, String stratumNo, String era, String leaderName);

    /**
     * 按主键查询地层详情（含厚度，供编辑回填）
     */
    StratumInfoDetailVO selectDetailByDbId(String dbId);

    /**
     * 新增地层信息
     */
    void addStratumInfo(StratumInfoRequestVO requestVO);

    /**
     * 更新地层信息
     */
    void updateStratumInfo(StratumInfoRequestVO requestVO);

    /**
     * 逻辑删除地层信息
     */
    void deleteStratumInfo(String dbId);
}
