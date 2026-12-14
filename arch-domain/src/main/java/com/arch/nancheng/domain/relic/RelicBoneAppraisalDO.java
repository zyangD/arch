package com.arch.nancheng.domain.relic;
import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/** 兽骨鉴定表 DO（行式清单 + 全列 JSON） */
@TableName(value = "relic_bone_appraisal", autoResultMap = true)
@Data
public class RelicBoneAppraisalDO implements Serializable {
    private static final long serialVersionUID = 1L;
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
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
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;
    private Boolean deleteFlag;
}
