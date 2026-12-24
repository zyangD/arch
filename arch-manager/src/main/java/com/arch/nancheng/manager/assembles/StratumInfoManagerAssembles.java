package com.arch.nancheng.manager.assembles;

import com.arch.nancheng.domain.stratum.StratumInfoDO;
import com.arch.nancheng.domain.stratum.StratumInfoDetailVO;
import com.arch.nancheng.domain.stratum.StratumInfoRequestVO;
import com.arch.nancheng.domain.stratum.StratumInfoVO;

/**
 * 地层信息 Manager 层对象转换工具
 */
public class StratumInfoManagerAssembles {

    /** DO → 列表 VO（不携带厚度） */
    public static StratumInfoVO convertToStratumInfoVO(StratumInfoDO source) {
        if (source == null) {
            return null;
        }
        StratumInfoVO target = new StratumInfoVO();
        target.setDbId(source.getDbId());
        target.setTrenchCode(source.getTrenchCode());
        target.setStratumNo(source.getStratumNo());
        target.setEra(source.getEra());
        target.setAreaCode(source.getAreaCode());
        target.setLeaderName(source.getLeaderName());
        target.setLeaderCode(source.getLeaderCode());
        return target;
    }

    /** DO → 详情 VO（含厚度与完整表单字段） */
    public static StratumInfoDetailVO convertToDetailVO(StratumInfoDO source) {
        if (source == null) {
            return null;
        }
        StratumInfoDetailVO target = new StratumInfoDetailVO();
        target.setDbId(source.getDbId());
        target.setTrenchCode(source.getTrenchCode());
        target.setStratumNo(source.getStratumNo());
        target.setEra(source.getEra());
        target.setSoilTexture(source.getSoilTexture());
        target.setSoilColor(source.getSoilColor());
        target.setInclusions(source.getInclusions());
        target.setThickness(source.getThickness());
        target.setDistributionRange(source.getDistributionRange());
        target.setAccumulationFeature(source.getAccumulationFeature());
        target.setAreaCode(source.getAreaCode());
        target.setLeaderName(source.getLeaderName());
        target.setLeaderCode(source.getLeaderCode());
        return target;
    }

    /** 请求 VO → DO（仅业务字段，主键/时间/删除标志由 manager 补齐） */
    public static StratumInfoDO convertToStratumInfoDO(StratumInfoRequestVO source) {
        if (source == null) {
            return null;
        }
        StratumInfoDO target = new StratumInfoDO();
        target.setDbId(source.getDbId());
        target.setTrenchCode(source.getTrenchCode());
        target.setStratumNo(source.getStratumNo());
        target.setEra(source.getEra());
        target.setSoilTexture(source.getSoilTexture());
        target.setSoilColor(source.getSoilColor());
        target.setInclusions(source.getInclusions());
        target.setThickness(source.getThickness());
        target.setDistributionRange(source.getDistributionRange());
        target.setAccumulationFeature(source.getAccumulationFeature());
        return target;
    }
}
