package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.relic.RelicPotteryWeightMapper;
import com.arch.nancheng.domain.relic.RelicPotteryWeightDO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightVO;
import com.arch.nancheng.manager.RelicPotteryWeightManager;
import com.arch.nancheng.manager.assembles.RelicPotteryWeightManagerAssembles;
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
 * 通过注入 dao 层的 {@link RelicPotteryWeightMapper} 完成数据访问，
 * 为上层 service 层提供可复用的业务数据能力。
 * </p>
 */
@Component
public class RelicPotteryWeightManagerImpl implements RelicPotteryWeightManager {

    /**
     * 陶片重量统计表 Mapper，由 dao 层提供
     */
    @Autowired
    private RelicPotteryWeightMapper relicPotteryWeightMapper;

    @Override
    public List<String> selectLayers(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return relicPotteryWeightMapper.selectLayers(relicCode.trim());
    }

    @Override
    public List<RelicPotteryWeightVO> selectByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return relicPotteryWeightMapper.selectByRelicCode(relicCode.trim()).stream()
                .map(RelicPotteryWeightManagerAssembles::convertToRelicPotteryWeightVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<RelicPotteryWeightVO> selectByRelicCodeAndLayer(String relicCode, String layerName) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        String layer = layerName == null ? "" : layerName.trim();
        return relicPotteryWeightMapper.selectByRelicCodeAndLayer(relicCode.trim(), layer).stream()
                .map(RelicPotteryWeightManagerAssembles::convertToRelicPotteryWeightVO)
                .collect(Collectors.toList());
    }

    @Override
    public void saveRelicPotteryWeight(RelicPotteryWeightDO relicPotteryWeightDO) {
        if (relicPotteryWeightDO == null) {
            return;
        }
        Date now = new Date();
        // ★ 必须按业务唯一键 upsert，不能直接 insert：
        //   前端编辑矩阵单元格时，首次保存该格还没有 dbId（新增），但用户再次编辑同一格时
        //   前端持有的 dbId 可能仍为空，直接 insert 会撞唯一键 uk_relic_layer_texture_color_pattern。
        //   故统一走「按业务键查 → 有则更新、无则插入」的逻辑。
        // ★ 查询时不能加 DELETE_FLAG=0 条件：逻辑删除的行仍占用唯一键
        //   （唯一索引不含 DELETE_FLAG），若查不到就会走 insert 而撞唯一键。
        //   故查出同业务键的全部行（含已删除），命中已删除行时做「复活」处理。
        QueryWrapper<RelicPotteryWeightDO> query = new QueryWrapper<>();
        query.select("DB_ID", "DELETE_FLAG")
                .eq("RELIC_CODE", relicPotteryWeightDO.getRelicCode())
                .eq("LAYER_NAME", relicPotteryWeightDO.getLayerName() == null ? "" : relicPotteryWeightDO.getLayerName())
                .eq("TEXTURE_TYPE", relicPotteryWeightDO.getTextureType())
                .eq("COLOR_TYPE", relicPotteryWeightDO.getColorType())
                .eq("BODY_COLOR", relicPotteryWeightDO.getBodyColor() == null ? "" : relicPotteryWeightDO.getBodyColor())
                .eq("PATTERN_NAME", relicPotteryWeightDO.getPatternName());
        RelicPotteryWeightDO exist = relicPotteryWeightMapper.selectOne(query);

        if (exist != null && exist.getDbId() != null) {
            UpdateWrapper<RelicPotteryWeightDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", exist.getDbId())
                    .set("WEIGHT", relicPotteryWeightDO.getWeight())
                    .set("REMARK", relicPotteryWeightDO.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            relicPotteryWeightMapper.update(null, update);
            // 回填主键，便于调用方与前端后续按主键操作
            relicPotteryWeightDO.setDbId(exist.getDbId());
            return;
        }

        relicPotteryWeightDO.setCreateTime(now);
        relicPotteryWeightDO.setUpdateTime(now);
        relicPotteryWeightDO.setDeleteFlag(false);
        relicPotteryWeightMapper.insert(relicPotteryWeightDO);
    }

    @Override
    public int upsertByBusinessKey(RelicPotteryWeightDO d) {
        if (d == null) {
            return 0;
        }
        Date now = new Date();
        // 查询时必须限定列：MyBatis-Plus 若不限定列会生成 SELECT 全字段语句，
        // 而本表在业务库中不存在其它列，会触发 BadSqlGrammarException
        // ★ 查询不能加 DELETE_FLAG=0：逻辑删除的行仍占用唯一键，查不到就会 insert 撞唯一键
        QueryWrapper<RelicPotteryWeightDO> query = new QueryWrapper<>();
        query.select("DB_ID", "DELETE_FLAG")
                .eq("RELIC_CODE", d.getRelicCode())
                .eq("LAYER_NAME", d.getLayerName() == null ? "" : d.getLayerName())
                .eq("TEXTURE_TYPE", d.getTextureType())
                .eq("COLOR_TYPE", d.getColorType())
                .eq("BODY_COLOR", d.getBodyColor() == null ? "" : d.getBodyColor())
                .eq("PATTERN_NAME", d.getPatternName());
        RelicPotteryWeightDO exist = relicPotteryWeightMapper.selectOne(query);

        if (exist != null && exist.getDbId() != null) {
            // 命中已逻辑删除的行时做「复活」：重置 DELETE_FLAG=0 并更新重量
            UpdateWrapper<RelicPotteryWeightDO> update = new UpdateWrapper<>();
            update.eq("DB_ID", exist.getDbId())
                    .set("WEIGHT", d.getWeight())
                    .set("REMARK", d.getRemark())
                    .set("DELETE_FLAG", 0)
                    .set("UPDATE_TIME", now);
            return relicPotteryWeightMapper.update(null, update);
        }

        d.setCreateTime(now);
        d.setUpdateTime(now);
        d.setDeleteFlag(false);
        relicPotteryWeightMapper.insert(d);
        return 1;
    }

    @Override
    public int upsertBatch(List<RelicPotteryWeightDO> list) {
        if (list == null || list.isEmpty()) {
            return 0;
        }
        int affected = 0;
        for (RelicPotteryWeightDO d : list) {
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
        return relicPotteryWeightMapper.deleteByRelicCodeAndLayer(relicCode.trim(), layer);
    }

    @Override
    public int deleteByRelicCode(String relicCode) {
        if (relicCode == null || relicCode.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   仅置 DELETE_FLAG=1 会让被删行继续占用唯一键，日后重新录入同格会撞唯一键
        return relicPotteryWeightMapper.deleteByRelicCode(relicCode.trim());
    }

    @Override
    public int deleteByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return 0;
        }
        // ★ 物理删除而非逻辑删除：唯一索引不含 DELETE_FLAG，
        //   若仅置 DELETE_FLAG=1，该行仍占用唯一键，日后重新录入同一格会撞唯一键
        return relicPotteryWeightMapper.deleteById(dbId.trim());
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
        return relicPotteryWeightMapper.deleteByRelicCodeAndPattern(relicCode.trim(), layer, patternName.trim());
    }

    @Override
    public String getRelicCodeByDbId(String dbId) {
        if (dbId == null || dbId.trim().isEmpty()) {
            return null;
        }
        // 限定列查询：MyBatis-Plus 若不限定列会生成 SELECT 全字段语句，
        // 而本表在业务库中不存在其它列，会触发 BadSqlGrammarException
        QueryWrapper<RelicPotteryWeightDO> query = new QueryWrapper<>();
        query.select("RELIC_CODE").eq("DB_ID", dbId.trim());
        RelicPotteryWeightDO d = relicPotteryWeightMapper.selectOne(query);
        return d == null ? null : d.getRelicCode();
    }

}
