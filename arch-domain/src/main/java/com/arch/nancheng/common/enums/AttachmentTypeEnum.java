package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 探方附件类型枚举
 * <p>
 * 用于约束探方附件上传时的文件类型，并提供与类型编码、中文名称的映射关系。
 * 编码与附件表中 {@code file_type} 字段的取值保持一致。
 * </p>
 */
@Getter
public enum AttachmentTypeEnum {

    /** 1 - 发掘记录 */
    EXCAVATION_RECORD(1, "发掘记录"),
    /** 2 - 发掘出土器物(标本)登记表 */
    ARTIFACT_REGISTER(2, "发掘出土器物登记表"),
    /** 3 - 陶片数量统计表 */
    POTTERY_COUNT(3, "陶片数量统计表"),
    /** 4 - 陶片重量统计表 */
    POTTERY_WEIGHT(4, "陶片重量统计表"),
    /** 5 - 器物统计表 */
    ARTIFACT_STATISTICS(5, "器物统计表"),
    /** 6 - 图片影像资料 */
    IMAGE_MATERIAL(6, "图片影像资料"),
    /** 7 - 绘图影像资料 */
    DRAWING_MATERIAL(7, "绘图影像资料"),
    /** 8 - 视频影像资料 */
    VIDEO_MATERIAL(8, "视频影像资料"),
    /** 9 - 三维建模 */
    MODEL_MATERIAL(9, "三维建模");

    /** 类型编码（对应附件表 file_type） */
    private final Integer code;

    /** 类型中文名称（用于生成附件文件名称） */
    private final String typeName;

    AttachmentTypeEnum(Integer code, String typeName) {
        this.code = code;
        this.typeName = typeName;
    }

    /**
     * 根据类型编码获取对应的枚举实例
     *
     * @param code 类型编码
     * @return 匹配的枚举实例；若编码为空或不存在则返回 null
     */
    public static AttachmentTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (AttachmentTypeEnum type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
