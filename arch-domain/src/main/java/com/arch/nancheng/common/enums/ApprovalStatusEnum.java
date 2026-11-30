package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 审批状态枚举（业务对象 DO 的 status 字段取值）
 * <p>粗粒度状态，便于列表统一展示；探方/遗迹的两轮细分（初审/终审节点）由 {@code approval_task} 承载。</p>
 */
@Getter
public enum ApprovalStatusEnum {

    /** 0 - 保存（尚未提交送审） */
    DRAFT(0, "保存"),
    /** 1 - 审批中（探方/遗迹=初审中；日记=单级审批中） */
    INITIAL_REVIEW(1, "审批中"),
    /** 2 - 初审通过，待发起人发起终审（仅探方/遗迹） */
    INITIAL_PASSED(2, "初审通过待终审"),
    /** 3 - 终审中（仅探方/遗迹） */
    FINAL_REVIEW(3, "终审中"),
    /** 4 - 已通过（终审通过 / 日记审批通过） */
    APPROVED(4, "已通过"),
    /** 5 - 已驳回（通用驳回，日记单级审批沿用；探方/遗迹改用 6/7 细分） */
    REJECTED(5, "已驳回"),
    /** 6 - 初审驳回（探方/遗迹：初审未通过，可重新发起初审） */
    INITIAL_REJECTED(6, "初审驳回"),
    /** 7 - 终审驳回（探方/遗迹：终审未通过，可重新发起终审，初审结果保留） */
    FINAL_REJECTED(7, "终审驳回"),
    /** 8 - 已撤销（探方/遗迹：组长或学生作为申请人在初审中/终审中主动撤销审批流；回到可编辑、可重新发起初审的状态） */
    WITHDRAWN(8, "已撤销");

    /** 状态编码（存库用） */
    private final Integer code;
    /** 状态中文名 */
    private final String statusName;

    ApprovalStatusEnum(Integer code, String statusName) {
        this.code = code;
        this.statusName = statusName;
    }

    /**
     * 根据编码获取枚举实例
     *
     * @param code 状态编码
     * @return 匹配的枚举实例；空或不存在返回 null
     */
    public static ApprovalStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (ApprovalStatusEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }
}
