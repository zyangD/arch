package com.arch.nancheng.service;

import com.arch.nancheng.domain.relic.RelicArtifactCardVO;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

/** 器物卡片服务 */
public interface RelicArtifactCardService {
    Map<String, Object> listPage(String relicCode, int pageNum, int pageSize);
    List<RelicArtifactCardVO> listAll(String relicCode);
    void save(RelicArtifactCardVO vo);
    int importBatch(String relicCode, List<RelicArtifactCardVO> items, String mode);
    void delete(String dbId);
    Map<String, Object> parseDocx(MultipartFile file);
    String getRelicCodeByDbId(String dbId);
    byte[] exportTemplateDocx(String relicCode);
    byte[] exportStatDocx(String relicCode);
}
