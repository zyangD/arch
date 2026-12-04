package com.arch.nancheng.domain.relic;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 陶片纹饰字典 VO
 */
@Data
public class PotteryPatternVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private String dbId;

    /** 纹饰名称 */
    private String patternName;

    /** 排序号 */
    private Integer sortNo;

    /** 备注 */
    private String remark;

    /** 插入时间 */
    private Date createTime;

}
