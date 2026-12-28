package com.arch.nancheng.service;

import com.arch.nancheng.domain.relic.RelicStatSignatureDO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 遗迹统计表导入签名信息服务
 * <p>负责从上传的统计表 Word 文档中提取表格下方的「统计人 / 填表时间 / 审核人」，
 * 供统计表下载时回填页尾。</p>
 */
public interface RelicStatSignatureService {

    /** 从导入的 docx 中提取并保存签名信息；文档无签名信息时忽略，不影响导入主流程 */
    void saveFromDocx(String relicCode, Integer fileType, String layerName, MultipartFile file);

    /** 按 (遗迹编号, 统计表类型, 层位) 查询已保存的签名信息；无记录返回 null */
    RelicStatSignatureDO get(String relicCode, Integer fileType, String layerName);

}
