package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.relic.*;
import com.arch.nancheng.manager.RelicBrickTileManager;
import com.arch.nancheng.manager.RelicInfoManager;
import com.arch.nancheng.manager.assembles.RelicBrickTileManagerAssembles;
import com.arch.nancheng.service.RelicBrickTileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;

/** 瓦片/砖块统计表 Service 实现 */
@Service
public class RelicBrickTileServiceImpl implements RelicBrickTileService {

    @Autowired private RelicBrickTileManager manager;
    @Autowired private RelicInfoManager relicInfoManager;

    @Override
    public List<RelicBrickTileVO> listData(String relicCode, String layerName, Integer statType) {
        return manager.listData(relicCode, layerName == null ? "" : layerName, statType);
    }

    @Override
    public List<String> listLayers(String relicCode, Integer statType) {
        return manager.listLayers(relicCode, statType);
    }

    @Override
    public List<RelicBrickTileRequestVO.Row> listRows(String relicCode, String layerName, Integer statType) {
        List<RelicBrickTileRequestVO.Row> out = new ArrayList<RelicBrickTileRequestVO.Row>();
        try {
            for (RelicBrickTileRowVO v : manager.listRows(relicCode, layerName == null ? "" : layerName, statType)) {
                RelicBrickTileRequestVO.Row r = new RelicBrickTileRequestVO.Row();
                r.setGroupName(v.getGroupName());
                r.setRowName(v.getRowName());
                r.setSortNo(v.getSortNo());
                out.add(r);
            }
        } catch (Exception ignored) {}
        return out;
    }

    @Override
    public void saveCell(RelicBrickTileRequestVO requestVO) {
        validateBase(requestVO);
        RelicBrickTileDO d = RelicBrickTileManagerAssembles.toDO(requestVO);
        if (d.getPieceCount() == null) d.setPieceCount(BigDecimal.ZERO);
        manager.upsert(d);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int importBatch(RelicBrickTileRequestVO requestVO) {
        validateBase(requestVO);
        String relicCode = requestVO.getRelicCode().trim();
        String layer = requestVO.getLayerName() == null ? "" : requestVO.getLayerName().trim();
        Integer statType = requestVO.getStatType();
        String mode = requestVO.getMode() == null ? "cover" : requestVO.getMode().trim();
        List<RelicBrickTileRequestVO.Item> items = requestVO.getItems();
        List<RelicBrickTileRequestVO.Row> rows = requestVO.getRowRows();

        if ((items == null || items.isEmpty()) && (rows == null || rows.isEmpty())) {
            throw new IllegalArgumentException("没有可导入的数据");
        }

        if ("replace".equalsIgnoreCase(mode)) {
            manager.deleteDataByLayer(relicCode, layer, statType);
        }

        // 批次内去重（按 分组|行|列），保留最后一条
        List<RelicBrickTileDO> list = new ArrayList<RelicBrickTileDO>();
        Set<String> seen = new HashSet<String>();
        if (items != null) {
            for (RelicBrickTileRequestVO.Item item : items) {
                if (item == null) continue;
                if (isBlank(item.getRowName())) throw new IllegalArgumentException("存在行标签为空的数据，请补齐后再导入");
                if (item.getClayType() == null) throw new IllegalArgumentException("行「" + item.getRowName() + "」缺少列类型");
                BigDecimal cnt = item.getPieceCount();
                if (cnt != null && cnt.compareTo(BigDecimal.ZERO) < 0) throw new IllegalArgumentException("行「" + item.getRowName() + "」数量非法");
                String key = norm(item.getGroupName()) + "|" + item.getRowName().trim() + "|" + item.getClayType();
                if (!seen.add(key)) {
                    for (int i = list.size() - 1; i >= 0; i--) {
                        RelicBrickTileDO e = list.get(i);
                        if (key.equals(norm(e.getGroupName()) + "|" + e.getRowName() + "|" + e.getClayType())) { list.remove(i); break; }
                    }
                }
                list.add(RelicBrickTileManagerAssembles.toDO(item, relicCode, layer, statType));
            }
        }
        int n = manager.upsertBatch(list);

        // 重建行清单：完全由本次导入的 rowRows 决定（replace/cover 均以文档行为准）
        if (rows != null && !rows.isEmpty()) {
            try { manager.rebuildRows(relicCode, layer, statType, rows); }
            catch (Exception ignored) {}
        }
        return n;
    }

    @Override
    public void deleteCell(String dbId) {
        if (isBlank(dbId)) throw new IllegalArgumentException("缺少主键，无法删除");
        manager.deleteDataByDbId(dbId.trim());
    }

    @Override
    public void deleteRow(String relicCode, String layerName, Integer statType, String groupName, String rowName) {
        if (isBlank(relicCode) || isBlank(rowName)) throw new IllegalArgumentException("参数不足，无法删除行");
        String layer = layerName == null ? "" : layerName.trim();
        manager.deleteDataByRow(relicCode.trim(), layer, statType, norm(groupName), rowName.trim());
        manager.deleteRow(relicCode.trim(), layer, statType, norm(groupName), rowName.trim());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addRow(String relicCode, String layerName, Integer statType, String groupName, String rowName) {
        if (isBlank(relicCode) || isBlank(rowName)) throw new IllegalArgumentException("参数不足，无法新增行");
        String layer = layerName == null ? "" : layerName.trim();
        List<RelicBrickTileRequestVO.Row> all = new ArrayList<RelicBrickTileRequestVO.Row>(listRows(relicCode, layer, statType));
        // 避免重复行
        for (RelicBrickTileRequestVO.Row r : all) {
            if (norm(r.getGroupName()).equals(norm(groupName)) && norm(r.getRowName()).equals(rowName.trim())) return;
        }
        RelicBrickTileRequestVO.Row nr = new RelicBrickTileRequestVO.Row();
        nr.setGroupName(norm(groupName)); nr.setRowName(rowName.trim()); nr.setSortNo(all.size() + 1);
        all.add(nr);
        manager.rebuildRows(relicCode, layer, statType, all);
    }

    @Override
    public String getRelicCodeByDbId(String dbId) {
        return manager.getRelicCodeByDbId(dbId);
    }

    @Override
    public String parseDocxTable(MultipartFile file, Integer statType) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("请选择要导入的 Word 文件");
        String name = file.getOriginalFilename();
        if (name != null && name.toLowerCase().endsWith(".doc")) {
            throw new IllegalArgumentException("请上传 .docx 格式（旧版 .doc 请先另存为 .docx）");
        }
        byte[] bytes;
        try { bytes = file.getBytes(); }
        catch (IOException e) { throw new IllegalArgumentException("读取上传文件失败：" + e.getMessage()); }
        return BrickTileDocxReader.extractTableTsv(bytes, statType == null ? 1 : statType);
    }

    @Override
    public byte[] exportStatDocx(String relicCode, String layerName, Integer statType, String recorderName) {
        if (isBlank(relicCode)) throw new IllegalArgumentException("遗迹编号不能为空");
        RelicInfoDO relic = relicInfoManager.selectByRelicCode(relicCode.trim());
        if (relic == null) throw new IllegalArgumentException("遗迹不存在：" + relicCode);
        String layer = layerName == null ? "" : layerName.trim();
        List<RelicBrickTileVO> data = manager.listData(relicCode.trim(), layer, statType);

        // 行清单顺序优先，数据中额外出现的行追加在后
        List<String[]> rowKeys = new ArrayList<String[]>(); // {groupName,rowName}
        Set<String> seenKey = new HashSet<String>();
        for (RelicBrickTileRequestVO.Row r : listRows(relicCode.trim(), layer, statType)) {
            String k = norm(r.getGroupName()) + "|" + r.getRowName();
            if (seenKey.add(k)) rowKeys.add(new String[]{norm(r.getGroupName()), r.getRowName()});
        }
        for (RelicBrickTileVO v : data) {
            String k = norm(v.getGroupName()) + "|" + v.getRowName();
            if (seenKey.add(k)) rowKeys.add(new String[]{norm(v.getGroupName()), v.getRowName()});
        }
        if (rowKeys.isEmpty()) throw new IllegalArgumentException("该遗迹暂无统计数据，请先录入后再导出");

        Map<String, BigDecimal> idx = new HashMap<String, BigDecimal>();
        for (RelicBrickTileVO v : data) idx.put(cellKey(v.getGroupName(), v.getRowName(), v.getClayType()), v.getPieceCount());

        int[] clayTypes = (statType == 1) ? new int[]{1, 2} : new int[]{1};
        String[] clayNames = (statType == 1) ? new String[]{"泥质红陶", "泥质灰陶"} : new String[]{"残块数量"};

        List<BrickTileDocxBuilder.RowData> rows = new ArrayList<BrickTileDocxBuilder.RowData>();
        for (String[] rk : rowKeys) {
            BrickTileDocxBuilder.RowData rd = new BrickTileDocxBuilder.RowData(rk[0], rk[1]);
            for (int ct : clayTypes) rd.values.put(ct, idx.get(cellKey(rk[0], rk[1], ct)));
            rows.add(rd);
        }

        BrickTileDocxBuilder.Meta meta = new BrickTileDocxBuilder.Meta();
        meta.year = relic.getYear() == null ? "" : String.valueOf(relic.getYear());
        meta.trenchCode = nullToEmpty(relic.getTrenchCode());
        meta.unitNo = formatUnitNo(relic.getRelicCode(), layer);
        meta.recorder = nullToEmpty(recorderName);
        meta.date = new SimpleDateFormat("yyyy-MM-dd").format(new Date());

        return BrickTileDocxBuilder.build(statType, meta, rows, clayTypes, clayNames);
    }

    private String cellKey(String group, String row, Integer clay) {
        return norm(group) + "|" + (row == null ? "" : row.trim()) + "|" + clay;
    }

    private String formatUnitNo(String relicCode, String layerName) {
        String code = nullToEmpty(relicCode), layer = nullToEmpty(layerName);
        if (layer.isEmpty()) return code;
        if (layer.matches("\\d+")) {
            try {
                int n = Integer.parseInt(layer);
                if (n >= 1 && n <= 20) return code + "-" + (char) (0x2460 + n - 1);
                return code + "-(" + n + ")";
            } catch (Exception ignored) {}
        }
        return code + "-" + layer;
    }

    private void validateBase(RelicBrickTileRequestVO v) {
        if (v == null) throw new IllegalArgumentException("数据不能为空");
        if (isBlank(v.getRelicCode())) throw new IllegalArgumentException("遗迹编号不能为空");
        if (v.getStatType() == null || (v.getStatType() != 1 && v.getStatType() != 2)) {
            throw new IllegalArgumentException("统计类型非法（1=瓦片 2=砖块）");
        }
    }

    private String norm(String s) { return s == null ? "" : s.trim(); }
    private String nullToEmpty(String s) { return s == null ? "" : s.trim(); }
    private boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }
}
