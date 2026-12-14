package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.relic.RelicArtifactCardDO;
import com.arch.nancheng.domain.relic.RelicArtifactCardVO;
import com.arch.nancheng.manager.RelicArtifactCardManager;
import com.arch.nancheng.manager.assembles.RelicArtifactCardManagerAssembles;
import com.arch.nancheng.service.RelicArtifactCardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/** 器物卡片服务实现 */
@Service
public class RelicArtifactCardServiceImpl implements RelicArtifactCardService {
    @Autowired private RelicArtifactCardManager manager;

    @Override
    public Map<String, Object> listPage(String relicCode, int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 20;
        int total = manager.countByRelicCode(relicCode);
        List<RelicArtifactCardVO> list = manager.selectPage(relicCode, (pageNum - 1) * pageSize, pageSize);
        Map<String, Object> res = new HashMap<String, Object>();
        res.put("list", list); res.put("total", total); res.put("pageNum", pageNum);
        res.put("pageSize", pageSize); res.put("pages", (total + pageSize - 1) / pageSize);
        return res;
    }
    @Override public List<RelicArtifactCardVO> listAll(String relicCode) { return manager.selectByRelicCode(relicCode); }
    @Override public void save(RelicArtifactCardVO vo) { if (vo != null) manager.save(RelicArtifactCardManagerAssembles.convert(vo)); }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int importBatch(String relicCode, List<RelicArtifactCardVO> items, String mode) {
        if (relicCode == null || relicCode.trim().isEmpty()) return 0;
        String rc = relicCode.trim();
        if ("replace".equalsIgnoreCase(mode)) manager.deleteByRelicCode(rc);
        if (items == null || items.isEmpty()) return 0;
        List<RelicArtifactCardDO> dos = new ArrayList<RelicArtifactCardDO>();
        int sort = 0;
        for (RelicArtifactCardVO v : items) {
            if (v == null) continue;
            v.setRelicCode(rc);
            if (v.getSortNo() == null) v.setSortNo(sort);
            sort++;
            dos.add(RelicArtifactCardManagerAssembles.convert(v));
        }
        return manager.upsertBatch(dos);
    }
    @Override public void delete(String dbId) { manager.deleteByDbId(dbId); }

    @Override
    public Map<String, Object> parseDocx(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("上传文件不能为空");
        byte[] bytes;
        try { bytes = file.getBytes(); }
        catch (Exception e) { throw new IllegalArgumentException("读取上传文件失败：" + e.getMessage(), e); }
        ArtifactCardDocxReader.ParseResult r = ArtifactCardDocxReader.parse(bytes);
        Map<String, Object> res = new HashMap<String, Object>();
        res.put("excavYear", r.excavYear);
        res.put("trenchNo", r.trenchNo);
        res.put("items", r.rows);
        return res;
    }
    @Override public String getRelicCodeByDbId(String dbId) { return manager.getRelicCodeByDbId(dbId); }

    @Override
    public byte[] exportTemplateDocx(String relicCode) {
        ArtifactCardDocxBuilder.DocData d = new ArtifactCardDocxBuilder.DocData();
        d.relicCode = relicCode == null ? "" : relicCode;
        d.rows = Collections.emptyList();
        return ArtifactCardDocxBuilder.build(d);
    }
    @Override
    public byte[] exportStatDocx(String relicCode) {
        ArtifactCardDocxBuilder.DocData d = new ArtifactCardDocxBuilder.DocData();
        d.relicCode = relicCode == null ? "" : relicCode;
        d.rows = manager.selectByRelicCode(relicCode);
        return ArtifactCardDocxBuilder.build(d);
    }
}
