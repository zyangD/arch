package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 遗迹附件类型枚举
 * <p>
 * 用于约束遗迹附件上传时的文件类型，并提供与类型编码、中文名称的映射关系。
 * 编码与遗迹附件表 {@code relic_attachment.FILE_TYPE} 字段的取值保持一致（1~12）。
 * </p>
 */
@Getter
public enum RelicAttachmentTypeEnum {

    /** 1 - 发掘记录 */
    EXCAVATION_RECORD(1, "发掘记录"),
    /** 2 - 发掘记录表 */
    EXCAVATION_RECORD_FORM(2, "发掘记录表"),
    /** 3 - 出土器物登记 */
    ARTIFACT_REGISTER(3, "出土器物登记"),
    /** 4 - 陶片数量统计表 */
    POTTERY_COUNT(4, "陶片数量统计"),
    /** 5 - 陶片重量统计表 */
    POTTERY_WEIGHT(5, "陶片重量统计"),
    /** 6 - 器型统计表 */
    POTTERY_TYPE_STATISTICS(6, "器型统计"),
    /** 7 - 器物卡片 */
    ARTIFACT_CARD(7, "器物卡片"),
    /** 8 - 兽骨鉴定表 */
    ANIMAL_BONE_APPRAISAL(8, "兽骨鉴定"),
    /** 9 - 照片影像资料 */
    IMAGE_MATERIAL(9, "照片"),
    /** 10 - 绘图影像资料 */
    DRAWING_MATERIAL(10, "绘图影像"),
    /** 11 - 三维影像资料 */
    MODEL_MATERIAL(11, "三维影像"),
    /** 12 - 视频影像资料 */
    VIDEO_MATERIAL(12, "视频影像");

    /** 类型编码（对应遗迹附件表 FILE_TYPE） */
    private final Integer code;

    /** 类型中文名称（用于生成附件文件名称） */
    private final String typeName;

    RelicAttachmentTypeEnum(Integer code, String typeName) {
        this.code = code;
        this.typeName = typeName;
    }

    /**
     * 根据类型编码获取对应的枚举实例
     *
     * @param code 类型编码
     * @return 匹配的枚举实例；若编码为空或不存在则返回 null
     */
    public static RelicAttachmentTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (RelicAttachmentTypeEnum type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
