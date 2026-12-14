package com.arch.nancheng.domain.relic;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/** 兽骨鉴定表展示对象。dataJson 为全部列值 JSON，前端按表头定义渲染。 */
@Data
public class RelicBoneAppraisalVO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String dbId;
    private String relicCode;
    private Integer rowNo;
    private String siteName;
    private String trenchNo;
    private String unitName;
    private String eraName;
    private String species;
    private String boneName;
    private java.math.BigDecimal quantity;
    private java.math.BigDecimal weightG;
    private String dataJson;
    private Integer sortNo;
    private Date createTime;
    private Date updateTime;
}
