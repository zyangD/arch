package com.arch.nancheng.domain.relic;
import lombok.Data;
import java.io.Serializable;
import java.util.List;

/** 器物卡片请求对象 */
@Data
public class RelicArtifactCardRequestVO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String dbId;
    private String relicCode;
    /** 登记号 */
    private String regNo;
    /** 器名 */
    private String itemName;
    /** 器物号 */
    private String itemCode;
    /** 记录者 */
    private String recorder;
    /** 出土单位 */
    private String unitName;
    /** 时代 */
    private String eraName;
    /** 口内径 */
    private String mouthInnerD;
    /** 口外径 */
    private String mouthOuterD;
    /** 底内径 */
    private String baseInnerD;
    /** 底外径 */
    private String baseOuterD;
    /** 最大腹径 */
    private String maxBellyD;
    /** 最大腹径高 */
    private String maxBellyH;
    /** 通高 */
    private String totalHeight;
    /** 其他尺寸 */
    private String otherSize;
    /** 陶质 */
    private String potteryType;
    /** 器物描述 */
    private String description;
    /** 制作痕迹 */
    private String makingTrace;
    /** 使用痕迹 */
    private String useTrace;
    /** 其他 */
    private String other;
    /** 发掘年度 */
    private String excavYear;
    /** 探方号 */
    private String trenchNo;
    private Integer sortNo;
    private List<RelicArtifactCardVO> items;
    private String mode;
    private Integer pageNum = 1;
    private Integer pageSize = 20;
}
