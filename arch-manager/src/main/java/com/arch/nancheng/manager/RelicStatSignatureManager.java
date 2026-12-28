package com.arch.nancheng.manager;

import com.arch.nancheng.domain.relic.RelicStatSignatureDO;

/**
 * 遗迹统计表导入签名信息 Manager
 */
public interface RelicStatSignatureManager {

    /** 按 (遗迹编号, 统计表类型, 层位) 查询签名信息；不存在返回 null */
    RelicStatSignatureDO selectByKey(String relicCode, Integer fileType, String layerName);

    /** 保存或更新签名信息（按业务唯一键 upsert） */
    void saveOrUpdate(RelicStatSignatureDO signatureDO);

    /** 删除遗迹时物理清空该遗迹全部签名记录 */
    int deleteByRelicCode(String relicCode);

}
