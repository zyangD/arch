package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 审批业务类型枚举
 * <p>标识一条审批单关联的业务对象（探方 / 遗迹 / 日记），与审批链配置、业务表 status 联动。</p>
 */
@Getter
public enum ApprovalBizTypeEnum {

    /** 探方（两轮制：初审 + 终审） */
    TRENCH("trench", "探方"),
    /** 遗迹（两轮制：初审 + 终审） */
    RELIC("relic", "遗迹"),
    /** 日记（单级：学生提交、组长审批，组长提交本期跳过） */
    DIARY("diary", "日记");

    /** 业务类型编码（存库用，与前端约定一致） */
    private final String code;
    /** 业务类型中文名（用于消息标题与详情展示） */
    private final String bizName;

    ApprovalBizTypeEnum(String code, String bizName) {
        this.code = code;
        this.bizName = bizName;
    }

    /**
     * 根据编码获取枚举实例
     *
     * @param code 业务类型编码
     * @return 匹配的枚举实例；空或不存在返回 null
     */
    public static ApprovalBizTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (ApprovalBizTypeEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }
}
