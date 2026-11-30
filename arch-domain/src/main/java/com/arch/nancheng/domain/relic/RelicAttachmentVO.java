package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 遗迹附件信息 VO
 * <p>由 {@link RelicAttachmentDO} 转换而来，去除删除标志与更新时间字段。</p>
 */
@Data
public class RelicAttachmentVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 遗迹编号 */
    private String relicCode;

    /** 文件类型：1=发掘记录，2=发掘记录表，3=出土器物登记，4=陶片数量统计，5=陶片重量统计，6=器型统计，7=器物卡片，8=兽骨鉴定，9=图片影像，10=绘图影像，11=三维影像 */
    private Integer fileType;

    /**
     * 附件子分类：照片(fileType=9) 为发掘阶段 1~5；绘图(fileType=10) 为 1=电子版、2=扫描版；0=未分类。
     * <p>绘图与照片共用 SUB_TYPE 列，由 fileType 区分语义；前端照片按阶段、绘图按版本分组展示。</p>
     */
    private Integer subType;

    /** 文件名称 */
    private String fileName;

    /** 文件地址（存储路径 / URL） */
    private String fileUrl;

    /** 上传时间 */
    private LocalDateTime uploadTime;

    /** 插入时间 */
    private Date createTime;
}
