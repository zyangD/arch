package com.arch.nancheng.domain.relic;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 遗迹统计表导入签名信息 DO
 * <p>对应表 {@code relic_stat_signature}：按 (遗迹编号, 统计表类型, 层位)
 * 保存上传的 Word 统计表表格下方「统计人 / 填表时间 / 审核人（审核者）」三项信息，
 * 供「下载统计表」回填文档页尾签名行。</p>
 */
@TableName(value = "relic_stat_signature", autoResultMap = true)
@Data
public class RelicStatSignatureDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 遗迹编号 */
    private String relicCode;

    /** 统计表类型：4=陶片数量，5=陶片重量，6=器型 */
    private Integer fileType;

    /** 层位，空字符串表示未分层 */
    private String layerName;

    /** 统计人 */
    private String statistician;

    /** 填表时间（保留文档原文） */
    private String fillTime;

    /** 审核人 / 审核者 */
    private String reviewer;

    /** 插入时间 */
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;

    /** 更新时间 */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;

    /** 删除标志：0=正常，1=已删除 */
    private Boolean deleteFlag;

}
