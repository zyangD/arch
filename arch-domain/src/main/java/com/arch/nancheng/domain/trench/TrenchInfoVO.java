package com.arch.nancheng.domain.trench;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 探方信息实体类
 *
 */
@Data
public class TrenchInfoVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 探方编号（业务唯一键）
     */
    private String trenchCode;

    /**
     * 发掘区号
     */
    private String areaCode;

    /**
     * 探方负责人编号，todo:显示名字
     */
    private String leaderCode;

    /**
     * 探方负责人姓名
     */
    private String leaderName;

    /**
     * 发掘经过（长文本描述）
     */
    private String excaProcess;

    /**
     * 年度，如 2026
     */
    private Integer year;

    /**
     * 审批状态（见 ApprovalStatusEnum）
     */
    private Integer status;

}
