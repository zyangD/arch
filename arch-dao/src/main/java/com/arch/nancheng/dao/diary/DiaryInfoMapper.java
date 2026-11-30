package com.arch.nancheng.dao.diary;

import com.arch.nancheng.domain.diary.DiaryInfoDO;
import com.arch.nancheng.domain.diary.DiaryInfoVO;
import com.arch.nancheng.domain.diary.UserDiarySummaryVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 发掘日记 Mapper 接口
 * 继承 MyBatis-Plus BaseMapper，基础增删改查由其提供；
 * 日记汇总/列表等联表查询走手写 mapper xml（DiaryInfoMapper.xml）。
 */
public interface DiaryInfoMapper extends BaseMapper<DiaryInfoDO> {

    /**
     * 分页查询所有用户及其日记总量（排除已删除/禁用用户）
     * <p>以 user_info 为主表 LEFT JOIN diary_info 聚合出每个用户的日记数量与最近日记日期。</p>
     *
     * @param offset 偏移量，等于 (pageNum - 1) * pageSize
     * @param size   每页数量
     * @return 用户日记总量汇总列表
     */
    List<UserDiarySummaryVO> selectUserDiarySummaryPaged(@Param("offset") long offset, @Param("size") long size, @Param("visibleCodes") List<String> visibleCodes);

    /**
     * 统计参与日记汇总的用户总数（未删除且状态正常）
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户）
     * @return 总记录数
     */
    long countUsers(@Param("visibleCodes") List<String> visibleCodes);

    /**
     * 查询全部用户及其日记总量（不含分页，供 ZIP 批量导出使用）
     * <p>条件与 {@link #selectUserDiarySummaryPaged} 一致：仅统计未删除/正常状态、且至少有一条未删除日记的用户。</p>
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户，实现数据隔离）
     * @return 用户日记总量汇总列表
     */
    List<UserDiarySummaryVO> selectAllUserDiarySummary(@Param("visibleCodes") List<String> visibleCodes);

    /**
     * 查询指定用户的全部日记（排除已删除，按日记日期倒序），供 Word 导出使用
     *
     * @param userCode 用户编码
     * @return 日记列表（含 userName 派生字段）
     */
    List<DiaryInfoVO> selectDiaryByUser(@Param("userCode") String userCode);

    /**
     * 分页查询指定用户的日记列表（排除已删除，按日记日期倒序）
     * <p>LEFT JOIN user_info 一并取出用户姓名。</p>
     *
     * @param userCode 用户编码
     * @param offset   偏移量，等于 (pageNum - 1) * pageSize
     * @param size     每页数量
     * @return 日记列表（含 userName 派生字段）
     */
    List<DiaryInfoVO> selectDiaryPageByUser(@Param("userCode") String userCode,
                                            @Param("offset") long offset, @Param("size") long size);

    /**
     * 统计指定用户的日记总数（逻辑删除的不计入）
     *
     * @param userCode 用户编码
     * @return 日记总数
     */
    long countDiaryByUser(@Param("userCode") String userCode);

    /**
     * 根据主键查询单篇日记详情（LEFT JOIN user_info 取姓名），用于日记审核详情页展示
     *
     * @param dbId 日记主键
     * @return 日记详情 VO（含 userName 派生字段）；不存在返回 null
     */
    DiaryInfoVO selectDiaryDetailById(@Param("dbId") String dbId);
}
