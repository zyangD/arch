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
 * 遗迹附件实体类
 * 对应数据库表 relic_attachment
 * <p>仿照 trench_attachment 设计，以遗迹编号（RELIC_CODE）关联遗迹基本信息。</p>
 */
@TableName(value = "relic_attachment", autoResultMap = true)
@Data
public class RelicAttachmentDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 遗迹编号 */
    private String relicCode;

    /** 文件类型：1=发掘记录，2=发掘记录表，3=出土器物登记，4=陶片数量统计，5=陶片重量统计，6=器型统计，7=器物卡片，8=兽骨鉴定，9=图片影像，10=绘图影像，11=三维影像 */
    private Integer fileType;

    /**
     * 附件子分类：照片(fileType=9) 为发掘阶段 1~5（见 RelicPhotoPhaseEnum）；绘图(fileType=10) 为 1=电子版、2=扫描版；0=未分类。
     * <p>绘图与照片共用 SUB_TYPE 列，由 fileType 区分语义；前端绘图页签按此值分「电子版/扫描版」分组展示。</p>
     */
    private Integer subType;

    /** 文件名称 */
    private String fileName;

    /** 文件地址（存储路径 / URL） */
    private String fileUrl;

    /** 上传时间 */
    private java.time.LocalDateTime uploadTime;

    /** 插入时间 */
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;

    /** 更新时间 */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;

    /** 删除标志：0=正常,1=已删除 */
    private Boolean deleteFlag;

}
