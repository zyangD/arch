package com.arch.nancheng.domain.trench;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;

@TableName(value = "trench_register", autoResultMap = true)
@Data
public class TrenchRegisterDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 登记类型：1=陶片，2=石块，3=人骨，4=兽骨，5=土样，6=炭粒，7=植硅石 */
    private Integer regType;

    /** 登记编号 */
    private String regCode;

    /** 取样单位（位置） */
    private String sampleUnit;

    /** 样本名称 */
    @TableField("SAMPLE_NAME")
    private String sampleName;

    /** 数量 */
    private Integer quantity;

    /** 采集者 */
    private String collector;

    /** 起始时间 */
    private java.time.LocalDate startDate;

    /** 结束时间 */
    private java.time.LocalDate endDate;

    /** 备注 */
    private String remark;

    /** 插入时间 */
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;

    /** 更新时间 */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;

    /** 登记序号（按探方+模块累计，新增时自动赋值） */
    @TableField("SEQ_NO")
    private Integer seqNo;

    /** 删除标志：0=正常,1=已删除 */
    private Boolean deleteFlag;

}
