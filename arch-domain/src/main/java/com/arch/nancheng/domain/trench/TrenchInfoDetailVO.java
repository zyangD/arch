package com.arch.nancheng.domain.trench;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 探方详情 VO
 * <p>聚合探方基本信息及其关联的各登记/附件信息，用于按探方编号查询完整详情。</p>
 */
@Data
public class TrenchInfoDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 探方基本信息 */
    private TrenchInfoVO trenchInfo;

    /** 探方附件信息 */
    private List<TrenchAttachmentVO> attachments;

    /** 探方绘图登记信息 */
    private List<TrenchDrawingRegisterVO> drawingRegisters;

    /** 探方摄影登记信息 */
    private List<TrenchPhotographRegisterVO> photographRegisters;

    /** 探方登记模块信息 */
    private List<TrenchRegisterVO> registers;

    /** 探方 RTK 登记信息 */
    private List<TrenchRtkRegisterVO> rtkRegisters;

    /** 探方小件登记信息 */
    private List<TrenchSmallFindRegisterVO> smallFindRegisters;
}
