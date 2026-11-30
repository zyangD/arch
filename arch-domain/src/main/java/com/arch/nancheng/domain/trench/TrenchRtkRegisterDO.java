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

@TableName(value = "trench_rtk_register", autoResultMap = true)
@Data
public class TrenchRtkRegisterDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /** 探方编号 */
    private String trenchCode;

    /** 遗迹号 / 小件号 */
    private String relatedCode;

    /** 开口层位 */
    private String openLayer;

    /** 坐标，建议存「经度,纬度」或「x,y,z」 */
    private String coord;

    /** 点位名称（由原「名称/是否修改点位信息/二次打点/补充点位」拆分） */
    private String pointName;

    /** 是否修改点位信息：0=否，1=是 */
    private Boolean modifyPointFlag;

    /** 是否二次打点：0=否，1=是 */
    private Boolean secondPointFlag;

    /** 是否补充点位：0=否，1=是 */
    private Boolean suppPointFlag;

    /** 记录时间 */
    private java.time.LocalDateTime recordTime;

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
