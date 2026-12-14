package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.relic.RelicArtifactDO;
import com.arch.nancheng.domain.relic.RelicArtifactVO;
import com.arch.nancheng.manager.RelicArtifactManager;
import com.arch.nancheng.manager.assembles.RelicArtifactManagerAssembles;
import com.arch.nancheng.service.RelicArtifactService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/** 出土器物登记表服务实现 */
@Service
public class RelicArtifactServiceImpl implements RelicArtifactService {

    @Autowired
    private RelicArtifactManager manager;

    @Override
    public Map<String, Object> listPage(String relicCode, int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 20;
        int total = manager.countByRelicCode(relicCode);
        int offset = (pageNum - 1) * pageSize;
        List<RelicArtifactVO> list = manager.selectPage(relicCode, offset, pageSize);
        Map<String, Object> res = new HashMap<String, Object>();
        res.put("list", list);
        res.put("total", total);
        res.put("pageNum", pageNum);
        res.put("pageSize", pageSize);
        res.put("pages", (total + pageSize - 1) / pageSize);
        return res;
    }

    @Override
    public List<RelicArtifactVO> listAll(String relicCode) {
        return manager.selectByRelicCode(relicCode);
    }

    @Override
    public void save(RelicArtifactVO vo) {
        if (vo == null) return;
        manager.save(RelicArtifactManagerAssembles.convert(vo));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int importBatch(String relicCode, List<RelicArtifactVO> items, String mode) {
        if (relicCode == null || relicCode.trim().isEmpty()) return 0;
        String rc = relicCode.trim();
        if ("replace".equalsIgnoreCase(mode)) {
            manager.deleteByRelicCode(rc);
        }
        if (items == null || items.isEmpty()) return 0;
        List<RelicArtifactDO> dos = new ArrayList<RelicArtifactDO>();
        int sort = 0;
        for (RelicArtifactVO v : items) {
            if (v == null) continue;
            v.setRelicCode(rc);
            if (v.getSortNo() == null) v.setSortNo(sort);
            sort++;
            dos.add(RelicArtifactManagerAssembles.convert(v));
        }
        return manager.upsertBatch(dos);
    }

    @Override
    public void delete(String dbId) {
        manager.deleteByDbId(dbId);
    }

    @Override
    public Map<String, Object> parseDocx(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("上传文件不能为空");
        byte[] bytes;
        try { bytes = file.getBytes(); }
        catch (Exception e) { throw new IllegalArgumentException("读取上传文件失败：" + e.getMessage(), e); }
        ArtifactDocReader.ParseResult r = ArtifactDocReader.parse(bytes, file.getOriginalFilename());
        Map<String, Object> res = new HashMap<String, Object>();
        res.put("location", r.location);
        res.put("excavator", r.excavator);
        res.put("excavDate", r.excavDate);
        res.put("items", r.rows);
        return res;
    }

    @Override
    public String getRelicCodeByDbId(String dbId) {
        return manager.getRelicCodeByDbId(dbId);
    }

    @Override
    public byte[] exportTemplateDocx(String relicCode) {
        ArtifactDocxBuilder.DocData d = new ArtifactDocxBuilder.DocData();
        d.relicCode = relicCode == null ? "" : relicCode;
        d.location = "";
        d.excavator = "";
        d.excavDate = "";
        d.rows = Collections.emptyList();
        return ArtifactDocxBuilder.build(d);
    }

    @Override
    public byte[] exportStatDocx(String relicCode, String location, String excavator, String excavDate) {
        ArtifactDocxBuilder.DocData d = new ArtifactDocxBuilder.DocData();
        d.relicCode = relicCode == null ? "" : relicCode;
        d.location = location == null ? "" : location;
        d.excavator = excavator == null ? "" : excavator;
        d.excavDate = excavDate == null ? "" : excavDate;
        d.rows = manager.selectByRelicCode(relicCode);
        return ArtifactDocxBuilder.build(d);
    }
}
