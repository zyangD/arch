package com.arch.nancheng.domain.diary;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户日记总量汇总 VO
 * <p>用于日记管理页的"探方日记列表"：按用户汇总其日记数量，
 * 由 diary_info LEFT JOIN user_info 聚合查询直接映射。</p>
 */
@Data
public class UserDiarySummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户编码，关联 user_info.USER_CODE */
    private String userCode;

    /** 用户姓名 */
    private String userName;

    /** 角色：1=领队；2=学生 */
    private Integer role;

    /** 该用户的日记总量（逻辑删除的日记不计入） */
    private Long diaryCount;

    /** 最近一篇日记的日期，形如 2026-09-03；无日记时为 null */
    private String latestDiaryDate;
}
