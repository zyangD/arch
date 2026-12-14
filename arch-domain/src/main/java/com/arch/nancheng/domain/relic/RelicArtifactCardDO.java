package com.arch.nancheng.domain.relic;
import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/** 器物卡片 DO（一行 = 一张卡片） */
@TableName(value = "relic_artifact_card", autoResultMap = true)
@Data
public class RelicArtifactCardDO implements Serializable {
    private static final long serialVersionUID = 1L;
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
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
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;
    private Boolean deleteFlag;
}
