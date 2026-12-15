package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.trench.TrenchPotteryTypeMapper;
import com.arch.nancheng.domain.trench.TrenchPotteryTypeDO;
import com.arch.nancheng.domain.trench.TrenchPotteryTypeVO;
import com.arch.nancheng.manager.TrenchPotteryTypeManager;
import com.arch.nancheng.manager.assembles.TrenchPotteryTypeManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 陶片器型统计表 Manager 实现类
 * <p>
 * 通过注入 dao 层的 {@link TrenchPotteryTypeMapper} 完成数据访问，
 * 为上层 service 层提供可复用的业务数据能力。
 * </p>
 */
@Component
public class TrenchPotteryTypeManagerImpl implements TrenchPotteryTypeManager {

    /**
     * 陶片器型统计表 Mapper，由 dao 层提供
     */
    @Autowired
    private TrenchPotteryTypeMapper trenchPotteryPieceCountMapper;

    @Override
    public List<TrenchPotteryTypeVO> selectByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return trenchPotteryPieceCountMapper.selectByTrenchCode(trenchCode.trim()).stream()
                .map(TrenchPotteryTypeManagerAssembles::convertToTrenchPotteryTypeVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<TrenchPotteryTypeVO> selectByTrenchCodeAndLayer(String trenchCode, String layerName) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        String layer = layerName == null ? "" : layerName.trim();
        return trenchPotteryPieceCountMapper.selectByTrenchCodeAndLayer(trenchCode.trim(), layer).stream()
                .map(TrenchPotteryTypeManagerAssembles::convertToTrenchPotteryTypeVO)
                .collect(Collectors.toList());
    }

    @Override
    public void saveTrenchPotteryType(TrenchPotteryTypeDO trenchPotteryPieceCountDO) {
        if (trenchPotteryPieceCountDO == null) {
            return;
        }
        Date now = new Date();
        // ★ 必须按业务唯一键 upsert，不能直接 insert：
        //   前端编辑矩阵单元格时，首次保存该格还没有 dbId（新增），但用户再次编辑同一格时
        //   前端持有的 dbId 可能仍为空，直接 insert 会撞唯一键 uk_type_trench_layer_texture_color_pattern。
        //   故统一走「按业务键查 → 有则更新、无则插入」的逻辑。
        // ★ 查询时不能加 DELETE_FLAG=0 条件：逻辑删除的行仍占用唯一键
        //   （唯一索引不含 DELETE_FLAG），若查不到就会走 insert 而撞唯一键。
        //   故查出同业务键的全部行（含已删除），命中已删除行时做「复活」处理。
        QueryWrapper<TrenchPotteryTypeDO> query = new QueryWrapper<>();
        query.select("DB_ID", "DELETE_FLAG")
                .eq("TRENCH_CODE", trenchPotteryPieceCountDO.getTrenchCode())
                .eq("LAYER_NAME", trenchPotteryPieceCountDO.getLayerName() == null ? "" : trenchPotteryPieceCountDO.getLayerName())
                .eq("TEXTURE_TYPE", trenchPotteryPieceCountDO.getTextureType())
                .eq("COLOR_TYPE", trenchPotteryPieceCountDO.getColorType())
                .eq("BODY_COLOR", trenchPotteryPieceCountDO.getBodyColor() == null ? "" : trenchPotteryPieceCountDO.getBodyColor())
                .eq("PATTERN_NAME", trenchPotteryPieceCountDO.getPatternName());
        TrenchPotteryTypeDO exist = trenchPotteryPieceCountMapper.selectOne(query);

        if (exist != null && exist.getDbId() != null) {
            UpdateWrapper<TrenchPotteryTypeDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", exist.getDbId())
                    .set("PIECE_COUNT", trenchPotteryPieceCountDO.getPieceCount())
                    .set("REMARK", trenchPotteryPieceCountDO.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            trenchPotteryPieceCountMapper.update(null, update);
            // 回填主键，便于调用方与前端后续按主键操作
            trenchPotteryPieceCountDO.setDbId(exist.getDbId());
            return;
        }

        trenchPotteryPieceCountDO.setCreateTime(now);
        trenchPotteryPieceCountDO.setUpdateTime(now);
        trenchPotteryPieceCountDO.setDeleteFlag(false);
        trenchPotteryPieceCountMapper.insert(trenchPotteryPieceCountDO);
    }

    @Override
    public int upsertByBusinessKey(TrenchPotteryTypeDO d) {
        if (d == null) {
            return 0;
        }
        Date now = new Date();
        // 查询时必须限定列：MyBatis-Plus 若不限定列会生成 SELECT 全字段语句，
        // 而本表在业务库中不存在其它列，会触发 BadSqlGrammarException
        // ★ 查询不能加 DELETE_FLAG=0：逻辑删除的行仍占用唯一键，查不到就会 insert 撞唯一键
        QueryWrapper<TrenchPotteryTypeDO> query = new QueryWrapper<>();
        query.select("DB_ID", "DELETE_FLAG")
                .eq("TRENCH_CODE", d.getTrenchCode())
                .eq("LAYER_NAME", d.getLayerName() == null ? "" : d.getLayerName())
                .eq("TEXTURE_TYPE", d.getTextureType())
                .eq("COLOR_TYPE", d.getColorType())
                .eq("BODY_COLOR", d.getBodyColor() == null ? "" : d.getBodyColor())
                .eq("PATTERN_NAME", d.getPatternName());
        TrenchPotteryTypeDO exist = trenchPotteryPieceCountMapper.selectOne(query);

        if (exist != null && exist.getDbId() != null) {
            // 命中已逻辑删除的行时做「复活」：重置 DELETE_FLAG=0 并更新数量
            UpdateWrapper<TrenchPotteryTypeDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", exist.getDbId())
                    .set("PIECE_COUNT", d.getPieceCount())
                    .set("REMARK", d.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            return trenchPotteryPieceCountMapper.update(null, update);
        }

        d.setCreateTime(now);
        d.setUpdateTime(now);
        d.setDeleteFlag(false);
        trenchPotteryPieceCountMapper.insert(d);
        return 1;
    }

    @Override
    public int upsertBatch(List<TrenchPotteryTypeDO> list) {
        if (list == null || list.isEmpty()) {
            return 0;
        }
        int affected = 0;
        for (TrenchPotteryTypeDO d : list) {
            affected += upsertByBusinessKey(d);
        }
        return affected;
    }

    @Override
    public int deleteByTrenchCodeAndLayer(String trenchCode, String layerName) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return 0;
        }
        String layer = layerName == null ? "" : layerName.trim();
        return trenchPotteryPieceCountMapper.deleteByTrenchCodeAndLayer(trenchCode.trim(), layer);
    }

    @Override
    public int deleteByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，日后重新录入同格会撞唯一键
        return trenchPotteryPieceCountMapper.deleteByTrenchCode(trenchCode.trim());
    }

    @Override
    public int deleteByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   若仅置 DELETE_FLAG=1，该行仍占用唯一键，日后重新录入同一格会撞唯一键
        return trenchPotteryPieceCountMapper.deleteById(dbId.trim());
    }

    @Override
    public int deleteByTrenchCodeAndPattern(String trenchCode, String patternName) {
        if (trenchCode == null || trenchCode.trim().isEmpty()
                || patternName == null || patternName.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，日后重新录入同格会撞唯一键
        return trenchPotteryPieceCountMapper.deleteByTrenchCodeAndPattern(trenchCode.trim(), patternName.trim());
    }

    @Override
    public String getTrenchCodeByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        // 限定列查询：MyBatis-Plus 若不限定列会生成 SELECT 全字段语句，
        // 而本表在业务库中不存在其它列，会触发 BadSqlGrammarException
        QueryWrapper<TrenchPotteryTypeDO> query = new QueryWrapper<>();
        query.select("TRENCH_CODE").eq("DB_ID", dbId.trim());
        TrenchPotteryTypeDO d = trenchPotteryPieceCountMapper.selectOne(query);
        return d == null ? null : d.getTrenchCode();
    }

}
