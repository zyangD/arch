package com.arch.nancheng.domain.diary;

import lombok.Data;

import java.io.Serializable;

/**
 * 发掘日记列表 VO
 * <p>用于"某用户的日记页面"分页展示：在日记字段基础上联表补充用户姓名。</p>
 */
@Data
public class DiaryInfoVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 用户编码，关联 user_info.USER_CODE */
    private String userCode;

    /** 用户姓名（LEFT JOIN user_info 派生） */
    private String userName;

    /** 日记日期，形如 2026-09-03 */
    private String diaryDate;

    /** 日记内容 */
    private String content;

    /** 天气（晴/多云/阴/雨/雪 等，可为空） */
    private String weather;

    /** 审批状态（见 ApprovalStatusEnum） */
    private Integer status;
}
