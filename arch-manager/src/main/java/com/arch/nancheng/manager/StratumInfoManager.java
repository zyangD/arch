package com.arch.nancheng.manager;

import com.arch.nancheng.domain.stratum.StratumInfoDO;
import com.arch.nancheng.domain.stratum.StratumInfoDetailVO;
import com.arch.nancheng.domain.stratum.StratumInfoRequestVO;
import com.arch.nancheng.domain.stratum.StratumInfoVO;

import java.util.List;

/**
 * 地层信息 Manager 接口
 * <p>处于 dao 层与 service 层之间，负责组合、编排 dao 层的基础数据访问能力。</p>
 */
public interface StratumInfoManager {

    /** 分页查询地层数据（已转换为 VO） */
    List<StratumInfoVO> selectAllPaged(long offset, long size, List<String> visibleCodes,
                                       String trenchCode, String stratumNo, String era, String leaderName);

    /** 统计未删除地层数据总条数，过滤条件与分页查询一致 */
    long countAll(List<String> visibleCodes, String trenchCode, String stratumNo, String era, String leaderName);

    /** 按主键查询地层详情（含厚度与派生字段），供编辑回填 */
    StratumInfoDetailVO selectDetailByDbId(String dbId);

    /** 按主键查询所属探方编号，供编辑/删除权限校验 */
    String selectTrenchCodeByDbId(String dbId);

    /** 保存新增地层信息 */
    void saveStratumInfo(StratumInfoRequestVO requestVO);

    /** 按主键更新地层信息 */
    void updateStratumInfo(StratumInfoRequestVO requestVO);

    /** 按主键逻辑删除地层信息 */
    void deleteStratumInfo(String dbId);
}
