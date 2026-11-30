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

@TableName(value = "trench_drawing_register", autoResultMap = true)
@Data
public class TrenchDrawingRegisterDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 绘图号 */
    private String drawingCode;

    /** 类型（总平面图/四壁图/层下平面图） */
    private String drawingType;

    /** 图名 */
    private String drawingName;

    /** 比例，如 1:100 */
    private String scale;

    /** 绘图时间 */
    private java.time.LocalDateTime drawingTime;

    /** 绘图方式 */
    private String drawingMethod;

    /** 绘图人 */
    private String draftsman;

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
