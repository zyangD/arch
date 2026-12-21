package com.arch.nancheng.domain.relic;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 陶片数量统计表 DO（遗迹级交叉统计矩阵）
 * <p>
 * 一行代表一个非空交叉单元：某遗迹 + 某层位 + 某陶质 + 某陶色 + 某胎色 + 某纹饰 的数量（件）。
 * 小计 / 合计 / 百分比不落库，由前端按实时数据计算，避免与源表口径对不上。
 * </p>
 */
@TableName(value = "relic_pottery_count", autoResultMap = true)
@Data
public class RelicPotteryCountDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 遗迹编号，关联 relic_info.RELIC_CODE */
    private String relicCode;

    /** 层位，取遗迹 OPEN_LAYER，空字符串表示未分层 */
    private String layerName;

    /** 陶质：1=夹砂，2=泥质 */
    private Integer textureType;

    /** 陶色：1=红，2=灰，3=褐，4=黑，5=黑皮，6=白，7=灰皮 */
    private Integer colorType;

    /** 胎色，如"红褐胎"，空字符串表示无细分 */
    private String bodyColor;

    /** 纹饰名称，关联 pottery_pattern.PATTERN_NAME */
    private String patternName;

    /** 数量（件） */
    private BigDecimal pieceCount;

    /** 备注 */
    private String remark;

    /** 插入时间 */
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;

    /** 更新时间 */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;

    /** 删除标志：0=正常，1=已删除 */
    private Boolean deleteFlag;

}
