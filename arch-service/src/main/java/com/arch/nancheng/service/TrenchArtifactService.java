package com.arch.nancheng.service;

import com.arch.nancheng.domain.trench.TrenchArtifactVO;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

/** 出土器物登记表服务 */
public interface TrenchArtifactService {

    /** 分页查询：返回 {list, total, pageNum, pageSize} */
    Map<String, Object> listPage(String trenchCode, int pageNum, int pageSize);

    /** 查询全部（导出用） */
    List<TrenchArtifactVO> listAll(String trenchCode);

    /** 保存/更新一条 */
    void save(TrenchArtifactVO vo);

    /** 批量导入（mode=replace 先清空该遗迹旧数据） */
    int importBatch(String trenchCode, List<TrenchArtifactVO> items, String mode);

    /** 删除一条 */
    void delete(String dbId);

    /** 解析上传的 doc/docx，返回 {location, excavator, excavDate, items} */
    Map<String, Object> parseDocx(MultipartFile file);

    /** 遗迹编号反查（权限用） */
    String getTrenchCodeByDbId(String dbId);

    /** 导出空白模板 docx */
    byte[] exportTemplateDocx(String trenchCode);

    /** 导出数据 docx（含元数据） */
    byte[] exportStatDocx(String trenchCode, String location, String excavator, String excavDate);
}
