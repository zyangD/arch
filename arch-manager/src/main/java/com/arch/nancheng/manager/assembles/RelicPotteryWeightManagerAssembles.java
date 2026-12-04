package com.arch.nancheng.manager.assembles;

import com.arch.nancheng.domain.relic.PotteryPatternDO;
import com.arch.nancheng.domain.relic.PotteryPatternVO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightDO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightRequestVO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightVO;

import java.math.BigDecimal;

/**
 * 陶片重量统计表 Manager 层对象转换工具
 * <p>
 * 负责将 DO 转换为对外 VO，转换过程中去除 deleteFlag 与 updateTime 字段。
 * ⚠️ 逐字段手写拷贝，漏 set 不会报错但 VO 字段恒为 null，务必保持字段齐全。
 * </p>
 */
public class RelicPotteryWeightManagerAssembles {

    /**
     * DO → VO
     */
    public static RelicPotteryWeightVO convertToRelicPotteryWeightVO(RelicPotteryWeightDO d) {
        if (d == null) {
            return null;
        }
        RelicPotteryWeightVO v = new RelicPotteryWeightVO();
        v.setDbId(d.getDbId());
        v.setRelicCode(d.getRelicCode());
        v.setLayerName(d.getLayerName());
        v.setTextureType(d.getTextureType());
        v.setColorType(d.getColorType());
        v.setBodyColor(d.getBodyColor());
        v.setPatternName(d.getPatternName());
        v.setWeight(d.getWeight());
        v.setRemark(d.getRemark());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    /**
     * RequestVO → DO（单格保存场景）
     */
    public static RelicPotteryWeightDO convertToRelicPotteryWeightDO(RelicPotteryWeightRequestVO v) {
        if (v == null) {
            return null;
        }
        RelicPotteryWeightDO d = new RelicPotteryWeightDO();
        d.setDbId(v.getDbId());
        d.setRelicCode(v.getRelicCode());
        d.setLayerName(normalize(v.getLayerName()));
        d.setTextureType(v.getTextureType());
        d.setColorType(v.getColorType());
        d.setBodyColor(normalize(v.getBodyColor()));
        d.setPatternName(v.getPatternName());
        d.setWeight(v.getWeight());
        d.setRemark(v.getRemark());
        return d;
    }

    /**
     * RequestVO.Item → DO（批量导入场景）
     */
    public static RelicPotteryWeightDO convertToRelicPotteryWeightDO(RelicPotteryWeightRequestVO.Item item,
                                                                    String relicCode,
                                                                    String layerName) {
        if (item == null) {
            return null;
        }
        RelicPotteryWeightDO d = new RelicPotteryWeightDO();
        d.setRelicCode(relicCode);
        d.setLayerName(normalize(layerName));
        d.setTextureType(item.getTextureType());
        d.setColorType(item.getColorType());
        d.setBodyColor(normalize(item.getBodyColor()));
        d.setPatternName(item.getPatternName());
        d.setWeight(item.getWeight() == null ? BigDecimal.ZERO : item.getWeight());
        d.setRemark(item.getRemark());
        return d;
    }

    /**
     * 纹饰字典 DO → VO
     */
    public static PotteryPatternVO convertToPotteryPatternVO(PotteryPatternDO d) {
        if (d == null) {
            return null;
        }
        PotteryPatternVO v = new PotteryPatternVO();
        v.setDbId(d.getDbId());
        v.setPatternName(d.getPatternName());
        v.setSortNo(d.getSortNo());
        v.setRemark(d.getRemark());
        v.setCreateTime(d.getCreateTime());
        return v;
    }

    /**
     * 空值归一：null → 空字符串
     * <p>LAYER_NAME / BODY_COLOR 在库中为 NOT NULL DEFAULT ''，且参与唯一键，
     * 若写入 null 会导致唯一索引去重失效，故统一归一为空串。</p>
     */
    private static String normalize(String v) {
        return v == null ? "" : v;
    }

}
