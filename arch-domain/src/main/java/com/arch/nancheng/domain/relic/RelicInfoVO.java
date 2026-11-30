package com.arch.nancheng.domain.relic;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.io.Serializable;

/**
 * 遗迹信息对外展示对象（VO）
 * <p>字段与遗迹数据管理页面的列一一对应，供 Controller 以 JSON 返回前端。</p>
 */
@Data
public class RelicInfoVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 年度，如 2026
     */
    private Integer year;

    /**
     * 遗迹编号（业务唯一键）
     */
    private String relicCode;

    /**
     * 遗迹名称
     */
    private String relicName;

    /**
     * 年代，如 商代
     */
    private String era;

    /**
     * 遗迹平面形状
     */
    private String planeShape;

    /**
     * 遗迹剖面形状
     */
    private String profileShape;

    /**
     * 开口层位，如 第③层下
     */
    private String openLayer;

    /**
     * 扰乱情况
     */
    private String disturbSituation;

    /**
     * 发掘方式
     */
    private String excavMethod;

    /**
     * 堆积特点
     */
    private String accumFeature;

    /**
     * 与其他遗迹关系
     */
    private String relicRelation;

    /**
     * 探方编号，关联 trench_info.TRENCH_CODE
     */
    private String trenchCode;

    /**
     * 工作区域（来自关联探方）
     */
    private String areaCode;

    /**
     * 负责人姓名（来自关联探方）
     */
    private String leaderName;

    /**
     * 负责人编号（来自关联探方 trench_info.LEADER_CODE）
     * 列表/编辑页据此判断当前登录人是否为该数据的探方负责人（学生/组长仅本人可编辑、可发起审批）。
     */
    private String leaderCode;

    /**
     * 审批状态（见 ApprovalStatusEnum）
     */
    private Integer status;
}
