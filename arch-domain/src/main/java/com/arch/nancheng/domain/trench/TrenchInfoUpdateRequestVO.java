package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;

/**
 * 探方基本信息更新请求对象
 * <p>用于「保存并返回列表」时持久化探方基本信息。当前可编辑字段仅为「发掘经过」，
 * 其余基本信息（年度 / 发掘区 / 探方编号 / 负责人）为只读展示，不参与更新。</p>
 */
@Data
public class TrenchInfoUpdateRequestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 探方编号（业务唯一键，必填）
     */
    private String trenchCode;

    /**
     * 发掘经过（长文本描述，对应表字段 EXCAV_PROCESS，上限 1000 字符）
     */
    private String excaProcess;
}
