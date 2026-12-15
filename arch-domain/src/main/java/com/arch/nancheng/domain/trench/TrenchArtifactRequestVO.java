package com.arch.nancheng.domain.trench;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/** 出土器物登记表请求对象：单格编辑 / 批量导入 / 分页查询 */
@Data
public class TrenchArtifactRequestVO implements Serializable {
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

    /** 批量导入：记录清单 */
    private List<TrenchArtifactVO> items;
    /** 导入模式：replace=整批替换，append=追加 */
    private String mode;

    /** 分页参数 */
    private Integer pageNum = 1;
    private Integer pageSize = 20;
}
