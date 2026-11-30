package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 遗迹照片发掘阶段枚举
 * <p>
 * 用于照片附件（{@code relic_attachment.FILE_TYPE = 9}）按发掘阶段分类，
 * 编码与 {@code relic_attachment.SUB_TYPE} 字段的取值保持一致（1~5）。
 * </p>
 */
@Getter
public enum RelicPhotoPhaseEnum {

    /** 1 - 发掘前期 */
    EARLY(1, "发掘前期"),
    /** 2 - 发掘中期 */
    MID(2, "发掘中期"),
    /** 3 - 发掘结束 */
    LATE(3, "发掘结束"),
    /** 4 - 建模照 */
    MODEL(4, "建模照"),
    /** 5 - 室内整理照 */
    INDOOR(5, "室内整理照");

    /** 阶段编码（对应遗迹附件表 SUB_TYPE） */
    private final Integer code;

    /** 阶段中文名称（用于存储文件名与导出目录名） */
    private final String phaseName;

    RelicPhotoPhaseEnum(Integer code, String phaseName) {
        this.code = code;
        this.phaseName = phaseName;
    }

    /**
     * 根据阶段编码获取对应的枚举实例
     *
     * @param code 阶段编码
     * @return 匹配的枚举实例；若编码为空或不存在则返回 null
     */
    public static RelicPhotoPhaseEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (RelicPhotoPhaseEnum phase : values()) {
            if (phase.code.equals(code)) {
                return phase;
            }
        }
        return null;
    }
}
