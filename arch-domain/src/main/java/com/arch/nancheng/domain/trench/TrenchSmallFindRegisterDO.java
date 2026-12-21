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

@TableName(value = "trench_small_find_register", autoResultMap = true)
@Data
public class TrenchSmallFindRegisterDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 出土编号 */
    private String findCode;

    /** 器物名称 */
    private String artifactName;

    /** 质地：0=石，1=骨，2=陶，3=铜，4=铁，5=砖，6=瓦，7=蚌，8=角，9=牙 */
    private Integer texture;

    /** 数量 */
    private Integer quantity;

    /** RTK 点位编号 */
    private String rtkCode;

    /** 小件坐标-西(米) */
    private String coordWest;

    /** 小件坐标-南(米) */
    private String coordSouth;

    /** 小件坐标-深(米) */
    private String coordDepth;

    /** 日期 */
    private java.time.LocalDate recordDate;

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
