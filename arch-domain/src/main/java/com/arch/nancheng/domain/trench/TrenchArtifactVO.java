package com.arch.nancheng.domain.trench;

import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/** 出土器物登记表展示对象 */
@Data
public class TrenchArtifactVO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String dbId;
    private String trenchCode;
    private Integer itemNo;
    private String category;
    private String itemName;
    private Integer quantity;
    private String condition;
    private String layerName;
    private String era;
    private String inspector;
    private String remark;
    private Integer sortNo;
    /**
     * 登记序号（探方页「器物标本」登记模块的「序号」列）。
     * <p>登记模块通用链路统一提交 seqNo（前端可编辑），器物表用 SORT_NO 存排序号，
     * 故本字段仅作请求侧别名：保存时映射到 sortNo，返回时由 sortNo 回填。</p>
     */
    private Integer seqNo;
    private Date createTime;
    private Date updateTime;
}
