package com.arch.nancheng.manager.assembles;

import com.arch.nancheng.domain.diary.DiaryInfoDO;
import com.arch.nancheng.domain.diary.DiaryInfoRequestVO;

/**
 * 发掘日记 Manager 层对象转换工具
 * <p>负责将前端提交的日记新增请求 VO 转换为待落库的 DO。</p>
 */
public class DiaryInfoManagerAssembles {

    /**
     * 将日记新增请求 VO 转换为待落库的 DO
     * <p>仅拷贝业务字段，主键、时间与删除标志由 manager 层保存时统一补齐。</p>
     *
     * @param requestVO 日记新增请求对象
     * @return 日记 DO（不含主键与时间字段），入参为 null 时返回 null
     */
    public static DiaryInfoDO convertToDiaryInfoDO(DiaryInfoRequestVO requestVO) {
        if (requestVO == null) {
            return null;
        }
        DiaryInfoDO diaryInfoDO = new DiaryInfoDO();
        diaryInfoDO.setDbId(requestVO.getDbId());
        diaryInfoDO.setUserCode(requestVO.getUserCode());
        diaryInfoDO.setContent(requestVO.getContent());
        diaryInfoDO.setWeather(requestVO.getWeather());
        diaryInfoDO.setExcavationProgress(requestVO.getExcavationProgress());
        diaryInfoDO.setStratigraphyAnalysis(requestVO.getStratigraphyAnalysis());
        diaryInfoDO.setRelicClearance(requestVO.getRelicClearance());
        diaryInfoDO.setSampleCollection(requestVO.getSampleCollection());
        diaryInfoDO.setRecordCompletion(requestVO.getRecordCompletion());
        diaryInfoDO.setLaborStatus(requestVO.getLaborStatus());
        diaryInfoDO.setOtherRemarks(requestVO.getOtherRemarks());
        diaryInfoDO.setIndoorSorting(requestVO.getIndoorSorting());
        // 日记日期为字符串（yyyy-MM-dd），转换为 java.util.Date 落库到 DATE 列
        if (requestVO.getDiaryDate() != null && !requestVO.getDiaryDate().trim().isEmpty()) {
            diaryInfoDO.setDiaryDate(java.sql.Date.valueOf(requestVO.getDiaryDate().trim()));
        }
        return diaryInfoDO;
    }
}
