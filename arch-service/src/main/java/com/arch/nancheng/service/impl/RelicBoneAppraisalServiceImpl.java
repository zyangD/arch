package com.arch.nancheng.service.impl;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalDO;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalVO;
import com.arch.nancheng.manager.RelicBoneAppraisalManager;
import com.arch.nancheng.manager.assembles.RelicBoneAppraisalManagerAssembles;
import com.arch.nancheng.service.RelicBoneAppraisalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@Service
public class RelicBoneAppraisalServiceImpl implements RelicBoneAppraisalService {
    @Autowired private RelicBoneAppraisalManager manager;

    @Override public Map<String,Object> listPage(String relicCode, int pageNum, int pageSize) {
        if (pageNum<1) pageNum=1; if (pageSize<1) pageSize=20;
        int total=manager.countByRelicCode(relicCode);
        List<RelicBoneAppraisalVO> list=manager.selectPage(relicCode,(pageNum-1)*pageSize,pageSize);
        Map<String,Object> res=new HashMap<String,Object>();
        res.put("list",list); res.put("total",total); res.put("pageNum",pageNum); res.put("pageSize",pageSize);
        res.put("pages",(total+pageSize-1)/pageSize); return res;
    }
    @Override public List<RelicBoneAppraisalVO> listAll(String relicCode){ return manager.selectByRelicCode(relicCode); }
    @Override public List<Map<String,String>> headers(){ return BoneAppraisalHeaders.asMaps(); }
    @Override public void save(RelicBoneAppraisalVO vo){ if(vo!=null) manager.save(RelicBoneAppraisalManagerAssembles.convert(vo)); }

    @Override public void updateCell(String dbId, String colKey, String colValue) {
        if (dbId==null||dbId.trim().isEmpty()||colKey==null||colKey.trim().isEmpty()) return;
        QueryHelper q = new QueryHelper(manager);
        RelicBoneAppraisalVO v = q.findByDbId(dbId.trim());
        if (v==null) return;
        Map<String,String> m = SimpleJson.read(v.getDataJson());
        m.put(colKey.trim(), colValue==null?"":colValue);
        v.setDataJson(SimpleJson.write(m));
        // 同步核心列
        String cv = colValue==null?"":colValue.trim();
        if ("A".equals(colKey)) v.setSiteName(cv);
        else if ("B".equals(colKey)) v.setTrenchNo(cv);
        else if ("C".equals(colKey)) v.setUnitName(cv);
        else if ("D".equals(colKey)) v.setEraName(cv);
        else if ("E".equals(colKey)) v.setSpecies(cv);
        else if ("F".equals(colKey)) v.setBoneName(cv);
        else if ("I".equals(colKey)) v.setQuantity(parseDec(cv));
        else if ("S".equals(colKey)) v.setWeightG(parseDec(cv));
        manager.save(RelicBoneAppraisalManagerAssembles.convert(v));
    }

    @Override @Transactional(rollbackFor=Exception.class)
    public int importBatch(String relicCode, List<RelicBoneAppraisalVO> items, String mode) {
        if (relicCode==null||relicCode.trim().isEmpty()) return 0;
        String rc=relicCode.trim();
        if ("replace".equalsIgnoreCase(mode)) manager.deleteByRelicCode(rc);
        if (items==null||items.isEmpty()) return 0;
        List<RelicBoneAppraisalDO> dos=new ArrayList<RelicBoneAppraisalDO>(); int sort=0;
        for (RelicBoneAppraisalVO v:items){ if(v==null) continue; v.setRelicCode(rc); if(v.getSortNo()==null) v.setSortNo(sort); sort++;
            dos.add(RelicBoneAppraisalManagerAssembles.convert(v)); }
        return manager.upsertBatch(dos);
    }
    @Override public void delete(String dbId){ manager.deleteByDbId(dbId); }

    @Override public Map<String,Object> parseExcel(MultipartFile file) {
        if (file==null||file.isEmpty()) throw new IllegalArgumentException("上传文件不能为空");
        byte[] bytes; try { bytes=file.getBytes(); } catch(Exception e){ throw new IllegalArgumentException("读取上传文件失败："+e.getMessage(),e); }
        BoneAppraisalExcelReader.ParseResult r=BoneAppraisalExcelReader.parse(bytes);
        Map<String,Object> res=new HashMap<String,Object>(); res.put("items",r.rows); return res;
    }
    @Override public String getRelicCodeByDbId(String dbId){ return manager.getRelicCodeByDbId(dbId); }

    @Override public byte[] exportTemplateXlsx(String relicCode){
        BoneAppraisalExcelBuilder.DocData d=new BoneAppraisalExcelBuilder.DocData(); d.rows=Collections.emptyList();
        return BoneAppraisalExcelBuilder.build(d);
    }
    @Override public byte[] exportStatXlsx(String relicCode){
        BoneAppraisalExcelBuilder.DocData d=new BoneAppraisalExcelBuilder.DocData(); d.rows=manager.selectByRelicCode(relicCode);
        return BoneAppraisalExcelBuilder.build(d);
    }
    private static java.math.BigDecimal parseDec(String s){
        if(s==null||s.trim().isEmpty()) return java.math.BigDecimal.ZERO;
        String t=s.trim().replaceAll("[^0-9.\\-]","");
        if(t.isEmpty()||".".equals(t)) return java.math.BigDecimal.ZERO;
        try{ return new java.math.BigDecimal(t);}catch(Exception e){return java.math.BigDecimal.ZERO;}
    }

    /** 借助 manager.selectByRelicCode 反查单条（按 dbId 过滤） */
    private static class QueryHelper {
        private final RelicBoneAppraisalManager manager;
        QueryHelper(RelicBoneAppraisalManager m){ this.manager=m; }
        RelicBoneAppraisalVO findByDbId(String dbId){
            String rc=manager.getRelicCodeByDbId(dbId);
            if(rc==null) return null;
            for (RelicBoneAppraisalVO v:manager.selectByRelicCode(rc)) if(dbId.equals(v.getDbId())) return v;
            return null;
        }
    }
}
