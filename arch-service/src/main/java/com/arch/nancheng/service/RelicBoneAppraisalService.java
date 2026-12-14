package com.arch.nancheng.service;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalVO;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

public interface RelicBoneAppraisalService {
    Map<String,Object> listPage(String relicCode, int pageNum, int pageSize);
    List<RelicBoneAppraisalVO> listAll(String relicCode);
    List<Map<String,String>> headers();
    void save(RelicBoneAppraisalVO vo);
    void updateCell(String dbId, String colKey, String colValue);
    int importBatch(String relicCode, List<RelicBoneAppraisalVO> items, String mode);
    void delete(String dbId);
    Map<String,Object> parseExcel(MultipartFile file);
    String getRelicCodeByDbId(String dbId);
    byte[] exportTemplateXlsx(String relicCode);
    byte[] exportStatXlsx(String relicCode);
}
