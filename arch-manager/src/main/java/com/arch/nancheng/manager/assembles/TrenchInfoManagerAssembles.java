package com.arch.nancheng.manager.assembles;

import com.arch.nancheng.domain.trench.*;

/**
 * 探方信息 Manager 层对象转换工具
 * <p>负责将 DO 转换为对外 VO，转换过程中去除 deleteFlag 与 updateTime 字段。</p>
 */
public class TrenchInfoManagerAssembles {

    public static TrenchInfoVO convertToTrenchInfoVO(TrenchInfoDO trenchInfoDO) {
        if (trenchInfoDO == null) {
            return null;
        }
        TrenchInfoVO trenchInfoVO = new TrenchInfoVO();
        trenchInfoVO.setDbId(trenchInfoDO.getDbId());
        trenchInfoVO.setTrenchCode(trenchInfoDO.getTrenchCode());
        trenchInfoVO.setAreaCode(trenchInfoDO.getAreaCode());
        trenchInfoVO.setLeaderCode(trenchInfoDO.getLeaderCode());
        trenchInfoVO.setLeaderName(trenchInfoDO.getLeaderName());
        trenchInfoVO.setExcaProcess(trenchInfoDO.getExcaProcess());
        trenchInfoVO.setYear(trenchInfoDO.getYear());
        // 携带探方基本信息表 STATUS：审批流通过 updateBizStatus 已把审批状态写回 trench_info.STATUS，
        // 列表「审批状态」列即以此为准展示（0保存/1审批中/2初审通过待终审/3终审中/4已通过/5已驳回）
        trenchInfoVO.setStatus(trenchInfoDO.getStatus());
        return trenchInfoVO;
    }

    public static TrenchAttachmentVO convertToTrenchAttachmentVO(TrenchAttachmentDO d) {
        if (d == null) {
            return null;
        }
        TrenchAttachmentVO v = new TrenchAttachmentVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setFileType(d.getFileType());
        v.setSubType(d.getSubType());
        v.setFileName(d.getFileName());
        v.setFileUrl(d.getFileUrl());
        v.setUploadTime(d.getUploadTime());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    public static TrenchDrawingRegisterVO convertToTrenchDrawingRegisterVO(TrenchDrawingRegisterDO d) {
        if (d == null) {
            return null;
        }
        TrenchDrawingRegisterVO v = new TrenchDrawingRegisterVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setDrawingCode(d.getDrawingCode());
        v.setDrawingType(d.getDrawingType());
        v.setDrawingName(d.getDrawingName());
        v.setScale(d.getScale());
        v.setDrawingTime(d.getDrawingTime());
        v.setDrawingMethod(d.getDrawingMethod());
        v.setDraftsman(d.getDraftsman());
        v.setRemark(d.getRemark());
        v.setSeqNo(d.getSeqNo());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    public static TrenchPhotographRegisterVO convertToTrenchPhotographRegisterVO(TrenchPhotographRegisterDO d) {
        if (d == null) {
            return null;
        }
        TrenchPhotographRegisterVO v = new TrenchPhotographRegisterVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setPhotoContent(d.getPhotoContent());
        v.setPhotoType(d.getPhotoType());
        v.setCameraType(d.getCameraType());
        v.setPhotoCode(d.getPhotoCode());
        v.setPhotoDir(d.getPhotoDir());
        v.setWeather(d.getWeather());
        v.setShootTime(d.getShootTime());
        v.setPhotographer(d.getPhotographer());
        v.setRemark(d.getRemark());
        v.setSeqNo(d.getSeqNo());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    public static TrenchRegisterVO convertToTrenchRegisterVO(TrenchRegisterDO d) {
        if (d == null) {
            return null;
        }
        TrenchRegisterVO v = new TrenchRegisterVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setRegType(d.getRegType());
        v.setRegCode(d.getRegCode());
        v.setSampleUnit(d.getSampleUnit());
        v.setSampleName(d.getSampleName());
        v.setQuantity(d.getQuantity());
        v.setCollector(d.getCollector());
        v.setStartDate(d.getStartDate());
        v.setEndDate(d.getEndDate());
        v.setRemark(d.getRemark());
        v.setSeqNo(d.getSeqNo());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    public static TrenchRegisterDO convertToTrenchRegisterDO(TrenchRegisterRequestVO v) {
        if (v == null) {
            return null;
        }
        TrenchRegisterDO d = new TrenchRegisterDO();
        d.setDbId(v.getDbId());
        d.setTrenchCode(v.getTrenchCode());
        d.setRegType(v.getRegType());
        d.setRegCode(v.getRegCode());
        d.setSampleUnit(v.getSampleUnit());
        d.setSampleName(v.getSampleName());
        d.setQuantity(v.getQuantity());
        d.setCollector(v.getCollector());
        d.setStartDate(v.getStartDate());
        d.setEndDate(v.getEndDate());
        d.setRemark(v.getRemark());
        return d;
    }

    public static TrenchRtkRegisterVO convertToTrenchRtkRegisterVO(TrenchRtkRegisterDO d) {
        if (d == null) {
            return null;
        }
        TrenchRtkRegisterVO v = new TrenchRtkRegisterVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setRelatedCode(d.getRelatedCode());
        v.setOpenLayer(d.getOpenLayer());
        v.setCoord(d.getCoord());
        v.setPointName(d.getPointName());
        v.setModifyPointFlag(d.getModifyPointFlag());
        v.setSecondPointFlag(d.getSecondPointFlag());
        v.setSuppPointFlag(d.getSuppPointFlag());
        v.setRecordTime(d.getRecordTime());
        v.setRemark(d.getRemark());
        v.setSeqNo(d.getSeqNo());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    public static TrenchSmallFindRegisterVO convertToTrenchSmallFindRegisterVO(TrenchSmallFindRegisterDO d) {
        if (d == null) {
            return null;
        }
        TrenchSmallFindRegisterVO v = new TrenchSmallFindRegisterVO();
        v.setDbId(d.getDbId());
        v.setTrenchCode(d.getTrenchCode());
        v.setFindCode(d.getFindCode());
        v.setArtifactName(d.getArtifactName());
        v.setTexture(d.getTexture());
        v.setQuantity(d.getQuantity());
        v.setRtkCode(d.getRtkCode());
        v.setCoordWest(d.getCoordWest());
        v.setCoordSouth(d.getCoordSouth());
        v.setCoordDepth(d.getCoordDepth());
        v.setRecordDate(d.getRecordDate());
        v.setRemark(d.getRemark());
        v.setSeqNo(d.getSeqNo());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    // ---------- 小件登记：请求 VO -> DO ----------

    public static TrenchSmallFindRegisterDO convertToTrenchSmallFindRegisterDO(TrenchSmallFindRegisterRequestVO v) {
        if (v == null) {
            return null;
        }
        TrenchSmallFindRegisterDO d = new TrenchSmallFindRegisterDO();
        d.setDbId(v.getDbId());
        d.setTrenchCode(v.getTrenchCode());
        d.setFindCode(v.getFindCode());
        d.setArtifactName(v.getArtifactName());
        d.setTexture(v.getTexture());
        d.setQuantity(v.getQuantity());
        d.setRtkCode(v.getRtkCode());
        d.setCoordWest(v.getCoordWest());
        d.setCoordSouth(v.getCoordSouth());
        d.setCoordDepth(v.getCoordDepth());
        d.setRecordDate(v.getRecordDate());
        d.setRemark(v.getRemark());
        return d;
    }

    // ---------- 绘图登记：请求 VO -> DO ----------

    public static TrenchDrawingRegisterDO convertToTrenchDrawingRegisterDO(TrenchDrawingRegisterRequestVO v) {
        if (v == null) {
            return null;
        }
        TrenchDrawingRegisterDO d = new TrenchDrawingRegisterDO();
        d.setDbId(v.getDbId());
        d.setTrenchCode(v.getTrenchCode());
        d.setDrawingCode(v.getDrawingCode());
        d.setDrawingType(v.getDrawingType());
        d.setDrawingName(v.getDrawingName());
        d.setScale(v.getScale());
        d.setDrawingTime(v.getDrawingTime());
        d.setDrawingMethod(v.getDrawingMethod());
        d.setDraftsman(v.getDraftsman());
        d.setRemark(v.getRemark());
        return d;
    }

    // ---------- 摄影登记：请求 VO -> DO ----------

    public static TrenchPhotographRegisterDO convertToTrenchPhotographRegisterDO(TrenchPhotographRegisterRequestVO v) {
        if (v == null) {
            return null;
        }
        TrenchPhotographRegisterDO d = new TrenchPhotographRegisterDO();
        d.setDbId(v.getDbId());
        d.setTrenchCode(v.getTrenchCode());
        d.setPhotoContent(v.getPhotoContent());
        d.setPhotoType(v.getPhotoType());
        d.setCameraType(v.getCameraType());
        d.setPhotoCode(v.getPhotoCode());
        d.setPhotoDir(v.getPhotoDir());
        d.setWeather(v.getWeather());
        d.setShootTime(v.getShootTime());
        d.setPhotographer(v.getPhotographer());
        d.setRemark(v.getRemark());
        return d;
    }

    // ---------- RTK 数据：请求 VO -> DO ----------

    public static TrenchRtkRegisterDO convertToTrenchRtkRegisterDO(TrenchRtkRegisterRequestVO v) {
        if (v == null) {
            return null;
        }
        TrenchRtkRegisterDO d = new TrenchRtkRegisterDO();
        d.setDbId(v.getDbId());
        d.setTrenchCode(v.getTrenchCode());
        d.setRelatedCode(v.getRelatedCode());
        d.setOpenLayer(v.getOpenLayer());
        d.setCoord(v.getCoord());
        d.setPointName(v.getPointName());
        d.setModifyPointFlag(v.getModifyPointFlag());
        d.setSecondPointFlag(v.getSecondPointFlag());
        d.setSuppPointFlag(v.getSuppPointFlag());
        d.setRecordTime(v.getRecordTime());
        d.setRemark(v.getRemark());
        return d;
    }

}
