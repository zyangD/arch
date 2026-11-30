package com.arch.nancheng.dao.report;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/**
 * 数据报表聚合查询 Mapper。
 * <p>各方法返回 {@code Map<String,Object>}，键为 SQL 中定义的列别名（小驼峰），
 * 由 {@code ReportManagerImpl} 在内存中按探方编号（TRENCH_CODE）聚合，
 * 避免脆弱的多表 GROUP BY / CASE WHEN SQL。</p>
 */
@Mapper
public interface ReportMapper {

    /** 所有未删除的探方：trenchCode / areaCode / leaderName */
    List<Map<String, Object>> selectAllTrenches();

    /** 所有未删除的遗迹：trenchCode / relicName / era */
    List<Map<String, Object>> selectAllRelics();

    /** 所有未删除的小件登记：trenchCode / texture */
    List<Map<String, Object>> selectAllSmallFinds();

    /** 所有未删除的通用登记：trenchCode / regType / quantity */
    List<Map<String, Object>> selectAllRegisters();

    /** 所有未删除的绘图登记：trenchCode / drawingType */
    List<Map<String, Object>> selectAllDrawings();

    /** 所有未删除的摄影登记：trenchCode / photoType */
    List<Map<String, Object>> selectAllPhotos();
}
