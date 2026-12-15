package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.trench.TrenchPotteryWeightMapper;
import com.arch.nancheng.domain.trench.TrenchPotteryWeightDO;
import com.arch.nancheng.domain.trench.TrenchPotteryWeightVO;
import com.arch.nancheng.manager.TrenchPotteryWeightManager;
import com.arch.nancheng.manager.assembles.TrenchPotteryWeightManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 陶片重量统计表 Manager 实现类
 * <p>
 * 通过注入 dao 层的 {@link TrenchPotteryWeightMapper} 完成数据访问，
 * 为上层 service 层提供可复用的业务数据能力。
 * </p>
 */
@Component
public class TrenchPotteryWeightManagerImpl implements TrenchPotteryWeightManager {

    /**
     * 陶片重量统计表 Mapper，由 dao 层提供
     */
    @Autowired
    private TrenchPotteryWeightMapper trenchPotteryWeightMapper;

    @Override
    public List<TrenchPotteryWeightVO> selectByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return trenchPotteryWeightMapper.selectByTrenchCode(trenchCode.trim()).stream()
                .map(TrenchPotteryWeightManagerAssembles::convertToTrenchPotteryWeightVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<TrenchPotteryWeightVO> selectByTrenchCodeAndLayer(String trenchCode, String layerName) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        String layer = layerName == null ? "" : layerName.trim();
        return trenchPotteryWeightMapper.selectByTrenchCodeAndLayer(trenchCode.trim(), layer).stream()
                .map(TrenchPotteryWeightManagerAssembles::convertToTrenchPotteryWeightVO)
                .collect(Collectors.toList());
    }

    @Override
    public void saveTrenchPotteryWeight(TrenchPotteryWeightDO trenchPotteryWeightDO) {
        if (trenchPotteryWeightDO == null) {
            return;
        }
        Date now = new Date();
        // ★ 必须按业务唯一键 upsert，不能直接 insert：
        //   前端编辑矩阵单元格时，首次保存该格还没有 dbId（新增），但用户再次编辑同一格时
        //   前端持有的 dbId 可能仍为空，直接 insert 会撞唯一键 uk_trench_layer_texture_color_pattern。
        //   故统一走「按业务键查 → 有则更新、无则插入」的逻辑。
        // ★ 查询时不能加 DELETE_FLAG=0 条件：逻辑删除的行仍占用唯一键
        //   （唯一索引不含 DELETE_FLAG），若查不到就会走 insert 而撞唯一键。
        //   故查出同业务键的全部行（含已删除），命中已删除行时做「复活」处理。
        QueryWrapper<TrenchPotteryWeightDO> query = new QueryWrapper<>();
        query.select("DB_ID", "DELETE_FLAG")
                .eq("TRENCH_CODE", trenchPotteryWeightDO.getTrenchCode())
                .eq("LAYER_NAME", trenchPotteryWeightDO.getLayerName() == null ? "" : trenchPotteryWeightDO.getLayerName())
                .eq("TEXTURE_TYPE", trenchPotteryWeightDO.getTextureType())
                .eq("COLOR_TYPE", trenchPotteryWeightDO.getColorType())
                .eq("BODY_COLOR", trenchPotteryWeightDO.getBodyColor() == null ? "" : trenchPotteryWeightDO.getBodyColor())
                .eq("PATTERN_NAME", trenchPotteryWeightDO.getPatternName());
        TrenchPotteryWeightDO exist = trenchPotteryWeightMapper.selectOne(query);

        if (exist != null && exist.getDbId() != null) {
            UpdateWrapper<TrenchPotteryWeightDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", exist.getDbId())
                    .set("WEIGHT", trenchPotteryWeightDO.getWeight())
                    .set("REMARK", trenchPotteryWeightDO.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            trenchPotteryWeightMapper.update(null, update);
            // 回填主键，便于调用方与前端后续按主键操作
            trenchPotteryWeightDO.setDbId(exist.getDbId());
            return;
        }

        trenchPotteryWeightDO.setCreateTime(now);
        trenchPotteryWeightDO.setUpdateTime(now);
        trenchPotteryWeightDO.setDeleteFlag(false);
        trenchPotteryWeightMapper.insert(trenchPotteryWeightDO);
    }

    @Override
    public int upsertByBusinessKey(TrenchPotteryWeightDO d) {
        if (d == null) {
            return 0;
        }
        Date now = new Date();
        // 查询时必须限定列：MyBatis-Plus 若不限定列会生成 SELECT 全字段语句，
        // 而本表在业务库中不存在其它列，会触发 BadSqlGrammarException
        // ★ 查询不能加 DELETE_FLAG=0：逻辑删除的行仍占用唯一键，查不到就会 insert 撞唯一键
        QueryWrapper<TrenchPotteryWeightDO> query = new QueryWrapper<>();
        query.select("DB_ID", "DELETE_FLAG")
                .eq("TRENCH_CODE", d.getTrenchCode())
                .eq("LAYER_NAME", d.getLayerName() == null ? "" : d.getLayerName())
                .eq("TEXTURE_TYPE", d.getTextureType())
                .eq("COLOR_TYPE", d.getColorType())
                .eq("BODY_COLOR", d.getBodyColor() == null ? "" : d.getBodyColor())
                .eq("PATTERN_NAME", d.getPatternName());
        TrenchPotteryWeightDO exist = trenchPotteryWeightMapper.selectOne(query);

        if (exist != null && exist.getDbId() != null) {
            // 命中已逻辑删除的行时做「复活」：重置 DELETE_FLAG=0 并更新重量
            UpdateWrapper<TrenchPotteryWeightDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", exist.getDbId())
                    .set("WEIGHT", d.getWeight())
                    .set("REMARK", d.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            return trenchPotteryWeightMapper.update(null, update);
        }

        d.setCreateTime(now);
        d.setUpdateTime(now);
        d.setDeleteFlag(false);
        trenchPotteryWeightMapper.insert(d);
        return 1;
    }

    @Override
    public int upsertBatch(List<TrenchPotteryWeightDO> list) {
        if (list == null || list.isEmpty()) {
            return 0;
        }
        int affected = 0;
        for (TrenchPotteryWeightDO d : list) {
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
        return trenchPotteryWeightMapper.deleteByTrenchCodeAndLayer(trenchCode.trim(), layer);
    }

    @Override
    public int deleteByTrenchCode(String trenchCode) {
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，日后重新录入同格会撞唯一键
        return trenchPotteryWeightMapper.deleteByTrenchCode(trenchCode.trim());
    }

    @Override
    public int deleteByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   若仅置 DELETE_FLAG=1，该行仍占用唯一键，日后重新录入同一格会撞唯一键
        return trenchPotteryWeightMapper.deleteById(dbId.trim());
    }

    @Override
    public int deleteByTrenchCodeAndPattern(String trenchCode, String patternName) {
        if (trenchCode == null || trenchCode.trim().isEmpty()
                || patternName == null || patternName.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，日后重新录入同格会撞唯一键
        return trenchPotteryWeightMapper.deleteByTrenchCodeAndPattern(trenchCode.trim(), patternName.trim());
    }

    @Override
    public String getTrenchCodeByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        // 限定列查询：MyBatis-Plus 若不限定列会生成 SELECT 全字段语句，
        // 而本表在业务库中不存在其它列，会触发 BadSqlGrammarException
        QueryWrapper<TrenchPotteryWeightDO> query = new QueryWrapper<>();
        query.select("TRENCH_CODE").eq("DB_ID", dbId.trim());
        TrenchPotteryWeightDO d = trenchPotteryWeightMapper.selectOne(query);
        return d == null ? null : d.getTrenchCode();
    }

}
