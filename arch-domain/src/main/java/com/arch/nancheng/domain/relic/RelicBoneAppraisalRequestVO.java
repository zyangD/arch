package com.arch.nancheng.domain.relic;
import lombok.Data;
import java.io.Serializable;
import java.util.List;

/** 兽骨鉴定表请求对象：单格编辑 / 批量导入 / 分页 */
@Data
public class RelicBoneAppraisalRequestVO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String dbId;
    private String relicCode;
    /** 单格编辑：列字母 key 与新值 */
    private String colKey;
    private String colValue;
    private String dataJson;
    private String siteName;
    private String trenchNo;
    private String unitName;
    private String eraName;
    private String species;
    private String boneName;
    private java.math.BigDecimal quantity;
    private java.math.BigDecimal weightG;
    private Integer rowNo;
    private Integer sortNo;

    /** 批量导入 */
    private List<RelicBoneAppraisalVO> items;
    private String mode;

    private Integer pageNum = 1;
    private Integer pageSize = 20;
}
