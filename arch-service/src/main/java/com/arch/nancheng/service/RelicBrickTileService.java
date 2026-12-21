package com.arch.nancheng.service;

import com.arch.nancheng.domain.relic.RelicBrickTileRequestVO;
import com.arch.nancheng.domain.relic.RelicBrickTileVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** 瓦片/砖块统计表 Service 接口 */
public interface RelicBrickTileService {

    List<RelicBrickTileVO> listData(String relicCode, String layerName, Integer statType);

    List<String> listLayers(String relicCode, Integer statType);

    /** 行清单：返回 [{groupName,rowName,sortNo}] 的 rowRows */
    List<RelicBrickTileRequestVO.Row> listRows(String relicCode, String layerName, Integer statType);

    void saveCell(RelicBrickTileRequestVO requestVO);

    /** 批量导入（replace=清空该遗迹该层位该类型再写入），同时按 rowRows 重建行清单 */
    int importBatch(RelicBrickTileRequestVO requestVO);

    void deleteCell(String dbId);

    /** 删除一行（含数据与行清单） */
    void deleteRow(String relicCode, String layerName, Integer statType, String groupName, String rowName);

    /** 新增一行清单（手工加行） */
    void addRow(String relicCode, String layerName, Integer statType, String groupName, String rowName);

    String getRelicCodeByDbId(String dbId);

    /**
     * 解析 Word（.docx）统计表
     * <p>statType=1 取「瓦片数量及器形统计表」(TABLE 0)，statType=2 取「砖块数量及器形统计表」(TABLE 1)。
     * 返回 TSV（合并单元格已展开），交由前端按行标签生成行清单并解析数值。</p>
     */
    String parseDocxTable(MultipartFile file, Integer statType);

    /** 导出统计表 Word（.docx），含数据与合计/百分比 */
    byte[] exportStatDocx(String relicCode, String layerName, Integer statType, String recorderName);
}
