package com.arch.nancheng.manager.assembles;

import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.domain.user.UserInfoVO;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户 Manager 层对象转换工具
 * <p>负责将 {@link UserInfoDO} 转换为对外 {@link UserInfoVO}，转换过程中天然剔除密码等敏感字段。</p>
 */
public class UserInfoManagerAssembles {

    /**
     * 将用户 DO 转换为对外 VO
     * <p>仅拷贝业务展示字段（dbId、userCode、userName、role、status），不含密码。</p>
     *
     * @param userInfoDO 用户 DO，可空
     * @return 用户 VO；入参为 null 时返回 null
     */
    public static UserInfoVO convertToUserInfoVO(UserInfoDO userInfoDO) {
        if (userInfoDO == null) {
            return null;
        }
        UserInfoVO userInfoVO = new UserInfoVO();
        userInfoVO.setDbId(userInfoDO.getDbId());
        userInfoVO.setUserCode(userInfoDO.getUserCode());
        userInfoVO.setUserName(userInfoDO.getUserName());
        userInfoVO.setRole(userInfoDO.getRole());
        userInfoVO.setStatus(userInfoDO.getStatus());
        userInfoVO.setFirstLogin(userInfoDO.getFirstLogin());
        userInfoVO.setManagerCode(userInfoDO.getManagerCode());
        return userInfoVO;
    }

    /**
     * 将用户 DO 列表批量转换为对外 VO 列表
     *
     * @param list 用户 DO 列表，可空
     * @return 用户 VO 列表；入参为 null 时返回 null
     */
    public static List<UserInfoVO> convertToUserInfoVOList(List<UserInfoDO> list) {
        if (list == null) {
            return null;
        }
        List<UserInfoVO> result = new ArrayList<>(list.size());
        for (UserInfoDO userInfoDO : list) {
            result.add(convertToUserInfoVO(userInfoDO));
        }
        return result;
    }
}
