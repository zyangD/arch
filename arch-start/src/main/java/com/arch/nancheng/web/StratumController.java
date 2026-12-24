package com.arch.nancheng.web;

import com.arch.nancheng.common.enums.ResultCodeEnum;
import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.stratum.StratumInfoDetailVO;
import com.arch.nancheng.domain.stratum.StratumInfoRequestVO;
import com.arch.nancheng.domain.stratum.StratumInfoVO;
import com.arch.nancheng.service.DataPermissionService;
import com.arch.nancheng.service.StratumInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;

/**
 * 地层数据管理控制器
 */
@RestController
@RequestMapping("/stratum")
public class StratumController {

    @Autowired
    private StratumInfoService stratumInfoService;

    @Autowired
    private DataPermissionService dataPermissionService;

    /** 请求级会话，供编辑权限守卫读取当前登录用户 */
    @Autowired
    private HttpSession session;

    /** 分页查询地层数据（按当前用户可见探方隔离） */
    @GetMapping("/listPage")
    public PageResult<StratumInfoVO> listPage(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                              @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                              @RequestParam(value = "trenchCode", required = false) String trenchCode,
                                              @RequestParam(value = "stratumNo", required = false) String stratumNo,
                                              @RequestParam(value = "era", required = false) String era,
                                              @RequestParam(value = "leaderName", required = false) String leaderName,
                                              HttpSession httpSession) {
        return stratumInfoService.selectAllPaged(pageNum, pageSize, httpSession, trenchCode, stratumNo, era, leaderName);
    }

    /** 按主键查询地层详情（含厚度，供编辑回填） */
    @GetMapping("/selectByDbId")
    public StratumInfoDetailVO selectByDbId(@RequestParam(value = "dbId") String dbId) {
        return stratumInfoService.selectDetailByDbId(dbId);
    }

    /** 新增地层：按探方编号校验编辑权限 */
    @PostMapping("/addStratumInfo")
    public String addStratumInfo(@RequestBody StratumInfoRequestVO requestVO) {
        dataPermissionService.assertCanEditTrench(session, requestVO == null ? null : requestVO.getTrenchCode());
        stratumInfoService.addStratumInfo(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 更新地层：按地层主键反查所属探方校验编辑权限 */
    @PostMapping("/updateStratumInfo")
    public String updateStratumInfo(@RequestBody StratumInfoRequestVO requestVO) {
        dataPermissionService.assertCanEditStratumByDbId(session, requestVO == null ? null : requestVO.getDbId());
        stratumInfoService.updateStratumInfo(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 逻辑删除地层：按地层主键反查所属探方校验编辑权限 */
    @PostMapping("/deleteStratumInfo")
    public String deleteStratumInfo(@RequestParam(value = "dbId") String dbId) {
        dataPermissionService.assertCanEditStratumByDbId(session, dbId);
        stratumInfoService.deleteStratumInfo(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }
}
