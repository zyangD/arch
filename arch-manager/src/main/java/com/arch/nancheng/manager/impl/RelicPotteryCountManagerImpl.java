package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.RelicPotteryCountMapper;
import com.arch.nancheng.domain.relic.RelicPotteryCountDO;
import com.arch.nancheng.domain.relic.RelicPotteryCountVO;
import com.arch.nancheng.manager.RelicPotteryCountManager;
import com.arch.nancheng.manager.assembles.RelicPotteryCountManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 陶片数量统计表 Manager 实现类
 * <p>
 * 通过注入 dao 层的 {@link RelicPotteryCountMapper} 完成数据访问，
 * 为上层 service 层提供可复用的业务数据能力。
 * </p>
 */
@Component
public class RelicPotteryCountManagerImpl implements RelicPotteryCountManager {

    /**
     * 陶片数量统计表 Mapper，由 dao 层提供
     */
    @Autowired
    private RelicPotteryCountMapper relicPotteryPieceCountMapper;

    @Override
    public List<String> selectLayers(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return relicPotteryPieceCountMapper.selectLayers(relicCode.trim());
    }

    @Override
    public List<RelicPotteryCountVO> selectByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return relicPotteryPieceCountMapper.selectByRelicCode(relicCode.trim()).stream()
                .map(RelicPotteryCountManagerAssembles::convertToRelicPotteryCountVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<RelicPotteryCountVO> selectByRelicCodeAndLayer(String relicCode, String layerName) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        String layer = layerName == null ? "" : layerName.trim();
        return relicPotteryPieceCountMapper.selectByRelicCodeAndLayer(relicCode.trim(), layer).stream()
                .map(RelicPotteryCountManagerAssembles::convertToRelicPotteryCountVO)
                .collect(Collectors.toList());
    }

    @Override
    public void saveRelicPotteryCount(RelicPotteryCountDO relicPotteryPieceCountDO) {
        if (relicPotteryPieceCountDO == null) {
            return;
        }
        Date now = new Date();
        // ★ 必须按业务唯一键 upsert，不能直接 insert：
        //   前端编辑矩阵单元格时，首次保存该格还没有 dbId（新增），但用户再次编辑同一格时
        //   前端持有的 dbId 可能仍为空，直接 insert 会撞唯一键 uk_count_relic_layer_texture_color_pattern。
        //   故统一走「按业务键查 → 有则更新、无则插入」的逻辑。
        // ★ 查询时不能加 DELETE_FLAG=0 条件：逻辑删除的行仍占用唯一键
        //   （唯一索引不含 DELETE_FLAG），若查不到就会走 insert 而撞唯一键。
        //   故查出同业务键的全部行（含已删除），命中已删除行时做「复活」处理。
        QueryWrapper<RelicPotteryCountDO> query = new QueryWrapper<>();
        query.select("DB_ID", "DELETE_FLAG")
                .eq("RELIC_CODE", relicPotteryPieceCountDO.getRelicCode())
                .eq("LAYER_NAME", relicPotteryPieceCountDO.getLayerName() == null ? "" : relicPotteryPieceCountDO.getLayerName())
                .eq("TEXTURE_TYPE", relicPotteryPieceCountDO.getTextureType())
                .eq("COLOR_TYPE", relicPotteryPieceCountDO.getColorType())
                .eq("BODY_COLOR", relicPotteryPieceCountDO.getBodyColor() == null ? "" : relicPotteryPieceCountDO.getBodyColor())
                .eq("PATTERN_NAME", relicPotteryPieceCountDO.getPatternName());
        RelicPotteryCountDO exist = relicPotteryPieceCountMapper.selectOne(query);

        if (exist != null && exist.getDbId() != null) {
            UpdateWrapper<RelicPotteryCountDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", exist.getDbId())
                    .set("PIECE_COUNT", relicPotteryPieceCountDO.getPieceCount())
                    .set("REMARK", relicPotteryPieceCountDO.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            relicPotteryPieceCountMapper.update(null, update);
            // 回填主键，便于调用方与前端后续按主键操作
            relicPotteryPieceCountDO.setDbId(exist.getDbId());
            return;
        }

        relicPotteryPieceCountDO.setCreateTime(now);
        relicPotteryPieceCountDO.setUpdateTime(now);
        relicPotteryPieceCountDO.setDeleteFlag(false);
        relicPotteryPieceCountMapper.insert(relicPotteryPieceCountDO);
    }

    @Override
    public int upsertByBusinessKey(RelicPotteryCountDO d) {
        if (d == null) {
            return 0;
        }
        Date now = new Date();
        // 查询时必须限定列：MyBatis-Plus 若不限定列会生成 SELECT 全字段语句，
        // 而本表在业务库中不存在其它列，会触发 BadSqlGrammarException
        // ★ 查询不能加 DELETE_FLAG=0：逻辑删除的行仍占用唯一键，查不到就会 insert 撞唯一键
        QueryWrapper<RelicPotteryCountDO> query = new QueryWrapper<>();
        query.select("DB_ID", "DELETE_FLAG")
                .eq("RELIC_CODE", d.getRelicCode())
                .eq("LAYER_NAME", d.getLayerName() == null ? "" : d.getLayerName())
                .eq("TEXTURE_TYPE", d.getTextureType())
                .eq("COLOR_TYPE", d.getColorType())
                .eq("BODY_COLOR", d.getBodyColor() == null ? "" : d.getBodyColor())
                .eq("PATTERN_NAME", d.getPatternName());
        RelicPotteryCountDO exist = relicPotteryPieceCountMapper.selectOne(query);

        if (exist != null && exist.getDbId() != null) {
            // 命中已逻辑删除的行时做「复活」：重置 DELETE_FLAG=0 并更新数量
            UpdateWrapper<RelicPotteryCountDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", exist.getDbId())
                    .set("PIECE_COUNT", d.getPieceCount())
                    .set("REMARK", d.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            return relicPotteryPieceCountMapper.update(null, update);
        }

        d.setCreateTime(now);
        d.setUpdateTime(now);
        d.setDeleteFlag(false);
        relicPotteryPieceCountMapper.insert(d);
        return 1;
    }

    @Override
    public int upsertBatch(List<RelicPotteryCountDO> list) {
        if (list == null || list.isEmpty()) {
            return 0;
        }
        int affected = 0;
        for (RelicPotteryCountDO d : list) {
            affected += upsertByBusinessKey(d);
        }
        return affected;
    }

    @Override
    public int deleteByRelicCodeAndLayer(String relicCode, String layerName) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        String layer = layerName == null ? "" : layerName.trim();
        return relicPotteryPieceCountMapper.deleteByRelicCodeAndLayer(relicCode.trim(), layer);
    }

    @Override
    public int deleteByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，日后重新录入同格会撞唯一键
        return relicPotteryPieceCountMapper.deleteByRelicCode(relicCode.trim());
    }

    @Override
    public int deleteByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   若仅置 DELETE_FLAG=1，该行仍占用唯一键，日后重新录入同一格会撞唯一键
        return relicPotteryPieceCountMapper.deleteById(dbId.trim());
    }

    @Override
    public int deleteByRelicCodeAndPattern(String relicCode, String layerName, String patternName) {
        if (relicCode == null || relicCode.trim().isEmpty()
                || patternName == null || patternName.trim().isEmpty()) {
            return 0;
        }
        String layer = layerName == null ? "" : layerName.trim();
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，日后重新录入同格会撞唯一键
        return relicPotteryPieceCountMapper.deleteByRelicCodeAndPattern(relicCode.trim(), layer, patternName.trim());
    }

    @Override
    public String getRelicCodeByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        // 限定列查询：MyBatis-Plus 若不限定列会生成 SELECT 全字段语句，
        // 而本表在业务库中不存在其它列，会触发 BadSqlGrammarException
        QueryWrapper<RelicPotteryCountDO> query = new QueryWrapper<>();
        query.select("RELIC_CODE").eq("DB_ID", dbId.trim());
        RelicPotteryCountDO d = relicPotteryPieceCountMapper.selectOne(query);
        return d == null ? null : d.getRelicCode();
    }

}
