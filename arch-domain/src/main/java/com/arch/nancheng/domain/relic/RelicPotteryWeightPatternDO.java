package com.arch.nancheng.domain.relic;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 陶片重量统计表 —— 纹饰行清单 DO
 * <p>
 * 一行代表「某遗迹」下的一个<b>纹饰行（行标签）</b>，
 * 是陶片重量统计表「行集合与行序」的唯一真相。
 * </p>
 * <p>
 * ★ 与固定字典表 {@code pottery_pattern} 的分工：
 * 字典表只是「纹饰名登记簿」（跨遗迹统一命名），不决定行集合与行序；
 * 本表则由剪贴板导入时按剪贴板中纹饰的出现顺序自动写入。
 * </p>
 */
@TableName(value = "relic_pottery_weight_pattern", autoResultMap = true)
@Data
public class RelicPotteryWeightPatternDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 遗迹编号，关联 relic_info.RELIC_CODE */
    private String relicCode;

    /** 层位，空字符串表示未分层 */
    private String layerName;

    /** 纹饰名称（行标签） */
    private String patternName;

    /** 行序（升序）：剪贴板导入时按纹饰在剪贴板中的出现顺序分配 */
    private Integer sortNo;

    /** 插入时间 */
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;

    /** 更新时间 */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;

    /** 删除标志：0=正常，1=已删除 */
    private Boolean deleteFlag;

}
