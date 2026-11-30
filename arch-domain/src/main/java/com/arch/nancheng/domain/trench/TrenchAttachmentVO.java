package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 探方附件信息 VO
 * <p>由 {@link TrenchAttachmentDO} 转换而来，去除删除标志与更新时间字段。</p>
 */
@Data
public class TrenchAttachmentVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 文件类型：1=发掘记录，2=发掘出土器物(标本)登记表，3=陶片数量统计表，4=陶片重量统计表，5=器物统计表，6=图片影像资料，7=绘图影像资料，8=视频影像资料，9=三维建模 */
    private Integer fileType;

    /** 附件子分类：照片(1四壁照,2探方层下照,3小件照,4建模照,5室内整理照)；绘图(1电子版,2扫描版)；0=未分类 */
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