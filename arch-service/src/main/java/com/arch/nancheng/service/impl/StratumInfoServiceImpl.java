package com.arch.nancheng.service.impl;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.stratum.StratumInfoDetailVO;
import com.arch.nancheng.domain.stratum.StratumInfoRequestVO;
import com.arch.nancheng.domain.stratum.StratumInfoVO;
import com.arch.nancheng.manager.StratumInfoManager;
import com.arch.nancheng.service.StratumInfoService;
import com.arch.nancheng.service.UserInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.util.List;

/**
 * 地层信息 Service 实现类
 */
@Service
public class StratumInfoServiceImpl implements StratumInfoService {

    @Autowired
    private StratumInfoManager stratumInfoManager;

    @Autowired
    private UserInfoService userService;

    @Override
    public PageResult<StratumInfoVO> selectAllPaged(long pageNum, long pageSize, HttpSession session,
                                                    String trenchCode, String stratumNo, String era, String leaderName) {
        List<String> visibleCodes = userService.getVisibleUserCodes(session);
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
        long offset = (pageNum - 1) * pageSize;
        List<StratumInfoVO> list = stratumInfoManager.selectAllPaged(offset, pageSize, visibleCodes,
                trenchCode, stratumNo, era, leaderName);
        long total = stratumInfoManager.countAll(visibleCodes, trenchCode, stratumNo, era, leaderName);
        return PageResult.build(pageNum, pageSize, total, list);
    }

    @Override
    public StratumInfoDetailVO selectDetailByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("地层主键不能为空");
        }
        return stratumInfoManager.selectDetailByDbId(dbId);
    }

    @Override
    public void addStratumInfo(StratumInfoRequestVO requestVO) {
        validate(requestVO, false);
        stratumInfoManager.saveStratumInfo(requestVO);
    }

    @Override
    public void updateStratumInfo(StratumInfoRequestVO requestVO) {
        validate(requestVO, true);
        stratumInfoManager.updateStratumInfo(requestVO);
    }

    @Override
    public void deleteStratumInfo(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            throw new IllegalArgumentException("地层主键不能为空");
        }
        stratumInfoManager.deleteStratumInfo(dbId);
    }

    /** 新增/编辑统一校验：探方编号、地层序号必填，厚度不得为负数；编辑时主键必填 */
    private void validate(StratumInfoRequestVO vo, boolean update) {
        if (vo == null) {
            throw new IllegalArgumentException("地层数据不能为空");
        }
        if (update && (vo.getDbId() == null || vo.getDbId().trim().isEmpty())) {
            throw new IllegalArgumentException("地层主键不能为空");
        }
        if (vo.getTrenchCode() == null || vo.getTrenchCode().trim().isEmpty()) {
            throw new IllegalArgumentException("探方编号不能为空");
        }
        if (vo.getStratumNo() == null || vo.getStratumNo().trim().isEmpty()) {
            throw new IllegalArgumentException("地层序号不能为空");
        }
        if (vo.getThickness() != null && vo.getThickness().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("厚度不能为负数");
        }
        vo.setTrenchCode(vo.getTrenchCode().trim());
        vo.setStratumNo(vo.getStratumNo().trim());
    }
}
