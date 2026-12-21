package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 陶片数量统计表请求 VO
 * <p>
 * 承载两种写入场景：
 * ① 单格保存（{@link #dbId} 有值走更新，无值走新增）；
 * ② 批量导入（Excel 粘贴），用 {@link #items} 一次提交整批数据。
 * </p>
 */
@Data
public class RelicPotteryCountRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，单格修改时必填 */
    private String dbId;

    /** 遗迹编号，必填 */
    private String relicCode;

    /** 层位，空字符串表示未分层 */
    private String layerName;

    /** 陶质：1=夹砂，2=泥质 */
    private Integer textureType;

    /** 陶色：1=红，2=灰，3=褐，4=黑，5=黑皮，6=白，7=灰皮 */
    private Integer colorType;

    /** 胎色，空字符串表示无细分 */
    private String bodyColor;

    /** 纹饰名称 */
    private String patternName;

    /** 数量（件） */
    private BigDecimal pieceCount;

    /** 备注 */
    private String remark;

    /**
     * 批量导入模式：
     * cover = 按唯一键覆盖已有格（默认）；
     * replace = 先清空该遗迹该层位全部数据再写入。
     */
    private String mode;

    /**
     * 批量导入的纹饰行清单（按剪贴板中纹饰的出现顺序）
     * <p>
     * ★ 这是「行集合与行序」的唯一来源：导入后按本列表重建该遗迹的纹饰行清单，
     * 使矩阵的行随用户剪贴板内容自动变化，而不是被固定字典控制。
     * 为空时后端退化为「按导入项中纹饰首次出现的顺序」推导。
     * </p>
     */
    private List<String> patternRows;

    /** 批量导入的数据项列表 */
    private List<Item> items;

    /**
     * 批量导入的单个数据项
     */
    @Data
    public static class Item implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 陶质：1=夹砂，2=泥质 */
        private Integer textureType;

        /** 陶色：1=红，2=灰，3=褐，4=黑，5=黑皮，6=白，7=灰皮 */
        private Integer colorType;

        /** 胎色，空字符串表示无细分 */
        private String bodyColor;

        /** 纹饰名称 */
        private String patternName;

        /** 数量（件） */
        private BigDecimal pieceCount;

        /** 备注 */
        private String remark;

        /** 构造空列表，便于调用方直接 add */
        public List<Item> newList() {
            return new ArrayList<>();
        }

    }

}
