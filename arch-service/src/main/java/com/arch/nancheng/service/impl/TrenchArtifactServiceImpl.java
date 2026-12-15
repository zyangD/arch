package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.trench.TrenchArtifactDO;
import com.arch.nancheng.domain.trench.TrenchArtifactVO;
import com.arch.nancheng.manager.TrenchArtifactManager;
import com.arch.nancheng.manager.assembles.TrenchArtifactManagerAssembles;
import com.arch.nancheng.service.TrenchArtifactService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/** 出土器物登记表服务实现 */
@Service
public class TrenchArtifactServiceImpl implements TrenchArtifactService {

    @Autowired
    private TrenchArtifactManager manager;

    @Override
    public Map<String, Object> listPage(String trenchCode, int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 20;
        int total = manager.countByTrenchCode(trenchCode);
        int offset = (pageNum - 1) * pageSize;
        List<TrenchArtifactVO> list = manager.selectPage(trenchCode, offset, pageSize);
        Map<String, Object> res = new HashMap<String, Object>();
        res.put("list", list);
        res.put("total", total);
        res.put("pageNum", pageNum);
        res.put("pageSize", pageSize);
        res.put("pages", (total + pageSize - 1) / pageSize);
        return res;
    }

    @Override
    public List<TrenchArtifactVO> listAll(String trenchCode) {
        return manager.selectByTrenchCode(trenchCode);
    }

    @Override
    public void save(TrenchArtifactVO vo) {
        if (vo == null) return;
        manager.save(TrenchArtifactManagerAssembles.convert(vo));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int importBatch(String trenchCode, List<TrenchArtifactVO> items, String mode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) return 0;
        String rc = trenchCode.trim();
        if ("replace".equalsIgnoreCase(mode)) {
            manager.deleteByTrenchCode(rc);
        }
        if (items == null || items.isEmpty()) return 0;
        List<TrenchArtifactDO> dos = new ArrayList<TrenchArtifactDO>();
        int sort = 0;
        for (TrenchArtifactVO v : items) {
            if (v == null) continue;
            v.setTrenchCode(rc);
            if (v.getSortNo() == null) v.setSortNo(sort);
            sort++;
            dos.add(TrenchArtifactManagerAssembles.convert(v));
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
    public String getTrenchCodeByDbId(String dbId) {
        return manager.getTrenchCodeByDbId(dbId);
    }

    @Override
    public byte[] exportTemplateDocx(String trenchCode) {
        TrenchArtifactDocxBuilder.DocData d = new TrenchArtifactDocxBuilder.DocData();
        d.trenchCode = trenchCode == null ? "" : trenchCode;
        d.location = "";
        d.excavator = "";
        d.excavDate = "";
        d.rows = Collections.emptyList();
        return TrenchArtifactDocxBuilder.build(d);
    }

    @Override
    public byte[] exportStatDocx(String trenchCode, String location, String excavator, String excavDate) {
        TrenchArtifactDocxBuilder.DocData d = new TrenchArtifactDocxBuilder.DocData();
        d.trenchCode = trenchCode == null ? "" : trenchCode;
        d.location = location == null ? "" : location;
        d.excavator = excavator == null ? "" : excavator;
        d.excavDate = excavDate == null ? "" : excavDate;
        d.rows = manager.selectByTrenchCode(trenchCode);
        return TrenchArtifactDocxBuilder.build(d);
    }
}
