package com.arch.nancheng.manager.assembles;

import com.arch.nancheng.domain.relic.RelicAttachmentDO;
import com.arch.nancheng.domain.relic.RelicAttachmentVO;
import com.arch.nancheng.domain.relic.RelicInfoDO;
import com.arch.nancheng.domain.relic.RelicInfoRequestVO;
import com.arch.nancheng.domain.relic.RelicInfoVO;

/**
 * 遗迹信息 Manager 层对象转换工具
 * <p>负责将 DO 转换为对外 VO，转换过程中去除 deleteFlag 与 updateTime 字段。</p>
 */
public class RelicInfoManagerAssembles {

    public static RelicInfoVO convertToRelicInfoVO(RelicInfoDO relicInfoDO) {
        if (relicInfoDO == null) {
            return null;
        }
        RelicInfoVO relicInfoVO = new RelicInfoVO();
        relicInfoVO.setDbId(relicInfoDO.getDbId());
        relicInfoVO.setYear(relicInfoDO.getYear());
        relicInfoVO.setRelicCode(relicInfoDO.getRelicCode());
        relicInfoVO.setRelicName(relicInfoDO.getRelicName());
        relicInfoVO.setEra(relicInfoDO.getEra());
        relicInfoVO.setPlaneShape(relicInfoDO.getPlaneShape());
        relicInfoVO.setProfileShape(relicInfoDO.getProfileShape());
        relicInfoVO.setOpenLayer(relicInfoDO.getOpenLayer());
        relicInfoVO.setDisturbSituation(relicInfoDO.getDisturbSituation());
        relicInfoVO.setExcavMethod(relicInfoDO.getExcavMethod());
        relicInfoVO.setAccumFeature(relicInfoDO.getAccumFeature());
        relicInfoVO.setRelicRelation(relicInfoDO.getRelicRelation());
        relicInfoVO.setTrenchCode(relicInfoDO.getTrenchCode());
        // 派生字段：来自关联探方（leaderCode 供前端判定「数据负责人 = 当前登录人」）
        relicInfoVO.setAreaCode(relicInfoDO.getAreaCode());
        relicInfoVO.setLeaderName(relicInfoDO.getLeaderName());
        relicInfoVO.setLeaderCode(relicInfoDO.getLeaderCode());
        // 审批状态：必须透传，否则 VO.status 恒为 null，列表页 approvalStatusBadge 会兜底显示成「保存」
        relicInfoVO.setStatus(relicInfoDO.getStatus());
        return relicInfoVO;
    }

    /**
     * 将遗迹附件 DO 转换为对外 VO
     *
     * @param attachmentDO 遗迹附件 DO
     * @return 遗迹附件 VO，入参为 null 时返回 null
     */
    public static RelicAttachmentVO convertToRelicAttachmentVO(RelicAttachmentDO attachmentDO) {
        if (attachmentDO == null) {
            return null;
        }
        RelicAttachmentVO attachmentVO = new RelicAttachmentVO();
        attachmentVO.setDbId(attachmentDO.getDbId());
        attachmentVO.setRelicCode(attachmentDO.getRelicCode());
        attachmentVO.setFileType(attachmentDO.getFileType());
        attachmentVO.setSubType(attachmentDO.getSubType());
        attachmentVO.setFileName(attachmentDO.getFileName());
        attachmentVO.setFileUrl(attachmentDO.getFileUrl());
        attachmentVO.setUploadTime(attachmentDO.getUploadTime());
        attachmentVO.setCreateTime(attachmentDO.getCreateTime());
        return attachmentVO;
    }

    /**
     * 将前端提交的遗迹新增请求 VO 转换为待落库的 DO
     * <p>仅拷贝业务字段，主键、时间与删除标志由 manager 层保存时统一补齐。</p>
     *
     * @param requestVO 遗迹新增请求对象
     * @return 遗迹信息 DO（不含主键与时间字段）
     */
    public static RelicInfoDO convertToRelicInfoDO(RelicInfoRequestVO requestVO) {
        if (requestVO == null) {
            return null;
        }
        RelicInfoDO relicInfoDO = new RelicInfoDO();
        relicInfoDO.setDbId(requestVO.getDbId());
        relicInfoDO.setRelicCode(requestVO.getRelicCode());
        relicInfoDO.setTrenchCode(requestVO.getTrenchCode());
        relicInfoDO.setRelicName(requestVO.getRelicName());
        relicInfoDO.setEra(requestVO.getEra());
        relicInfoDO.setYear(requestVO.getYear());
        relicInfoDO.setPlaneShape(requestVO.getPlaneShape());
        relicInfoDO.setProfileShape(requestVO.getProfileShape());
        relicInfoDO.setOpenLayer(requestVO.getOpenLayer());
        relicInfoDO.setDisturbSituation(requestVO.getDisturbSituation());
        relicInfoDO.setExcavMethod(requestVO.getExcavMethod());
        relicInfoDO.setAccumFeature(requestVO.getAccumFeature());
        relicInfoDO.setRelicRelation(requestVO.getRelicRelation());
        return relicInfoDO;
    }
}
