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

@TableName(value = "trench_photograph_register", autoResultMap = true)
@Data
public class TrenchPhotographRegisterDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 拍摄内容 */
    private String photoContent;

    /** 类型（四壁照/层下照） */
    private String photoType;

    /** 相机类型 */
    private String cameraType;

    /** 摄影号 */
    private String photoCode;

    /** 摄影方向 */
    private String photoDir;

    /** 天气 */
    private String weather;

    /** 拍摄时间 */
    private java.time.LocalDateTime shootTime;

    /** 拍摄者 */
    private String photographer;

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
