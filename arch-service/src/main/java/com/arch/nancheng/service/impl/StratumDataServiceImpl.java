package com.arch.nancheng.service.impl;

import com.arch.nancheng.service.StratumDataService;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 地层编辑页结构化数据服务实现
 * <p>通过表名白名单 + 列名白名单校验，避免动态 SQL 注入；通用登记项按 REG_TYPE 区分模块。</p>
 */
@Service
public class StratumDataServiceImpl implements StratumDataService {

    private static final Map<String, String> TABLES = new HashMap<String, String>();
    static {
        // 登记项 13 模块（通用登记表按 REG_TYPE 区分）
        TABLES.put("smallfind", "stratum_small_find_register");
        TABLES.put("register", "stratum_register");
        TABLES.put("drawing", "stratum_drawing_register");
        TABLES.put("photo", "stratum_photograph_register");
        TABLES.put("rtk", "stratum_rtk_register");
        TABLES.put("specimen", "stratum_specimen");
        // 采集资料 10 模块
        TABLES.put("attachment", "stratum_attachment");
        TABLES.put("artifact", "stratum_artifact");
        TABLES.put("pottery_count", "stratum_pottery_count");
        TABLES.put("pottery_count_pattern", "stratum_pottery_count_pattern");
        TABLES.put("pottery_weight", "stratum_pottery_weight");
        TABLES.put("pottery_weight_pattern", "stratum_pottery_weight_pattern");
        TABLES.put("pottery_type", "stratum_pottery_type");
        TABLES.put("pottery_type_pattern", "stratum_pottery_type_pattern");
        TABLES.put("brick_tile", "stratum_brick_tile");
        TABLES.put("brick_tile_row", "stratum_brick_tile_row");
        TABLES.put("artifact_card", "stratum_artifact_card");
        TABLES.put("bone_appraisal", "stratum_bone_appraisal");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String table(String module) {
        String t = TABLES.get(module == null ? "" : module.trim());
        if (t == null) {
            throw new IllegalArgumentException("未知的地层数据模块：" + module);
        }
        return t;
    }

    private String col(String key) {
        if (key == null || !key.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("非法字段名：" + key);
        }
        return key.toUpperCase();
    }

    @Override
    public List<Map<String, Object>> list(String module, String stratumDbId, Integer regType, Integer fileType) {
        String t = table(module);
        StringBuilder sql = new StringBuilder("SELECT * FROM ").append(t)
                .append(" WHERE STRATUM_DB_ID=? AND DELETE_FLAG=0");
        List<Object> args = new ArrayList<Object>();
        args.add(stratumDbId);
        if (regType != null && "register".equals(module)) {
            sql.append(" AND REG_TYPE=?");
            args.add(regType);
        }
        if (fileType != null && "attachment".equals(module)) {
            sql.append(" AND FILE_TYPE=?");
            args.add(fileType);
        }
        sql.append(" ORDER BY DB_ID");
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    @Override
    public void save(String module, String stratumDbId, Map<String, Object> body) {
        String t = table(module);
        if (body == null || body.isEmpty()) {
            throw new IllegalArgumentException("保存数据不能为空");
        }
        Map<String, Object> data = new HashMap<String, Object>(body);
        String dbId = data.get("dbId") == null ? null : String.valueOf(data.get("dbId")).trim();
        data.remove("dbId");
        data.remove("DB_ID");
        data.remove("STRATUM_DB_ID");
        data.remove("DELETE_FLAG");
        data.remove("CREATE_TIME");
        data.remove("UPDATE_TIME");
        data.put("STRATUM_DB_ID", stratumDbId);
        if (dbId == null || dbId.isEmpty()) {
            data.put("DB_ID", UUID.randomUUID().toString().replace("-", ""));
            data.put("DELETE_FLAG", 0);
            data.put("CREATE_TIME", new java.util.Date());
            data.put("UPDATE_TIME", new java.util.Date());
            insert(t, data);
        } else {
            data.put("UPDATE_TIME", new java.util.Date());
            update(t, data, dbId, stratumDbId);
        }
    }

    private void insert(String table, Map<String, Object> data) {
        StringBuilder cols = new StringBuilder();
        StringBuilder marks = new StringBuilder();
        List<Object> args = new ArrayList<Object>();
        boolean first = true;
        for (Map.Entry<String, Object> e : data.entrySet()) {
            if (e.getValue() == null) continue;
            if (!first) { cols.append(','); marks.append(','); }
            cols.append(col(e.getKey()));
            marks.append('?');
            args.add(e.getValue());
            first = false;
        }
        String sql = "INSERT INTO " + table + " (" + cols + ") VALUES (" + marks + ")";
        jdbcTemplate.update(sql, args.toArray());
    }

    private void update(String table, Map<String, Object> data, String dbId, String stratumDbId) {
        StringBuilder sets = new StringBuilder();
        List<Object> args = new ArrayList<Object>();
        boolean first = true;
        for (Map.Entry<String, Object> e : data.entrySet()) {
            if (e.getValue() == null) continue;
            if (!first) sets.append(',');
            sets.append(col(e.getKey())).append("=?");
            args.add(e.getValue());
            first = false;
        }
        if (sets.length() == 0) return;
        String sql = "UPDATE " + table + " SET " + sets + " WHERE DB_ID=? AND STRATUM_DB_ID=?";
        args.add(dbId);
        args.add(stratumDbId);
        jdbcTemplate.update(sql, args.toArray());
    }

    @Override
    public void delete(String module, String stratumDbId, String dbId) {
        String t = table(module);
        jdbcTemplate.update("UPDATE " + t + " SET DELETE_FLAG=1, UPDATE_TIME=? WHERE DB_ID=? AND STRATUM_DB_ID=?",
                new java.util.Date(), dbId, stratumDbId);
    }

    @Override
    public void saveAttachment(String stratumDbId, Integer fileType, String fileName, String storedName) {
        String dbId = UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.update("INSERT INTO stratum_attachment (DB_ID,STRATUM_DB_ID,FILE_TYPE,FILE_NAME,FILE_URL,CREATE_TIME,UPDATE_TIME,DELETE_FLAG) "
                        + "VALUES (?,?,?,?,?,?,?,0)",
                dbId, stratumDbId, fileType, fileName, storedName, new java.util.Date(), new java.util.Date());
    }

    @Override
    public Map<String, Object> getAttachment(String dbId) {
        List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT * FROM stratum_attachment WHERE DB_ID=? AND DELETE_FLAG=0", dbId);
        return list.isEmpty() ? null : list.get(0);
    }

    private static final Map<String, List<String>> DOC_COLUMNS = new HashMap<String, List<String>>();
    static {
        DOC_COLUMNS.put("smallfind", Arrays.asList("出土编号","器物名称","质地","数量","RTK","西","南","深","日期","备注"));
        DOC_COLUMNS.put("register", Arrays.asList("编号","取样单位（位置）","名称","数量","采集者","起始时间","结束时间","备注"));
        DOC_COLUMNS.put("drawing", Arrays.asList("绘图号","图名","比例","绘图时间","绘图方式","绘图人","备注"));
        DOC_COLUMNS.put("photo", Arrays.asList("拍摄内容","相机类型","摄影号","拍摄方向","天气","时间","摄影者","备注"));
        DOC_COLUMNS.put("rtk", Arrays.asList("遗迹号/小件号","开口层位","坐标","名称/修改点位信息","时间","备注"));
        DOC_COLUMNS.put("specimen", Arrays.asList("编号","类别","器物名称","数量","现状","层次","时代","验收人","备注"));
    }

    private static final Map<String, List<String>> DOC_FIELDS = new HashMap<String, List<String>>();
    static {
        DOC_FIELDS.put("smallfind", Arrays.asList("FIND_CODE","ARTIFACT_NAME","TEXTURE","QUANTITY","RTK_CODE","COORD_WEST","COORD_SOUTH","COORD_DEPTH","RECORD_DATE","REMARK"));
        DOC_FIELDS.put("register", Arrays.asList("REG_CODE","SAMPLE_UNIT","SAMPLE_NAME","QUANTITY","COLLECTOR","START_DATE","END_DATE","REMARK"));
        DOC_FIELDS.put("drawing", Arrays.asList("DRAWING_CODE","DRAWING_NAME","SCALE","DRAWING_TIME","DRAWING_METHOD","DRAFTSMAN","REMARK"));
        DOC_FIELDS.put("photo", Arrays.asList("PHOTO_CONTENT","CAMERA_TYPE","PHOTO_CODE","PHOTO_DIR","WEATHER","SHOOT_TIME","PHOTOGRAPHER","REMARK"));
        DOC_FIELDS.put("rtk", Arrays.asList("RELATED_CODE","OPEN_LAYER","COORD","POINT_NAME","RECORD_TIME","REMARK"));
        DOC_FIELDS.put("specimen", Arrays.asList("ITEM_NO","CATEGORY","ITEM_NAME","QUANTITY","CONDITION_TYPE","LAYER_NAME","ERA","INSPECTOR","REMARK"));
    }

    private static final Map<String, String> TEXTURE_LABELS = new HashMap<String, String>();
    static {
        TEXTURE_LABELS.put("0","石");TEXTURE_LABELS.put("1","骨");TEXTURE_LABELS.put("2","陶");TEXTURE_LABELS.put("3","铜");
        TEXTURE_LABELS.put("4","铁");TEXTURE_LABELS.put("5","砖");TEXTURE_LABELS.put("6","瓦");TEXTURE_LABELS.put("7","蚌");
        TEXTURE_LABELS.put("8","角");TEXTURE_LABELS.put("9","牙");
    }

    @Override
    public byte[] buildRegisterDocx(String module, String stratumDbId, Integer regType, Integer statType, String title) {
        List<String> labels = DOC_COLUMNS.get(module);
        List<String> fields = DOC_FIELDS.get(module);
        if (labels == null || fields == null) {
            throw new IllegalArgumentException("该模块暂不支持导出Word登记表：" + module);
        }
        List<Map<String, Object>> rows = list(module, stratumDbId, regType, null);
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph p = doc.createParagraph();
            p.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun r = p.createRun();
            r.setText(title == null || title.trim().isEmpty() ? "登记表" : title.trim());
            r.setBold(true);
            XWPFTable table = doc.createTable(rows.size() + 1, labels.size() + 1);
            XWPFTableRow head = table.getRow(0);
            head.getCell(0).setText("序号");
            for (int i = 0; i < labels.size(); i++) {
                head.getCell(i + 1).setText(labels.get(i));
            }
            for (int i = 0; i < rows.size(); i++) {
                XWPFTableRow tr = table.getRow(i + 1);
                tr.getCell(0).setText(String.valueOf(i + 1));
                Map<String, Object> row = rows.get(i);
                for (int j = 0; j < fields.size(); j++) {
                    Object val = row.get(fields.get(j));
                    String text = val == null ? "" : String.valueOf(val);
                    if ("TEXTURE".equals(fields.get(j))) {
                        text = TEXTURE_LABELS.getOrDefault(text, text);
                    }
                    tr.getCell(j + 1).setText(text);
                }
            }
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成登记表失败：" + e.getMessage(), e);
        }
    }
}
