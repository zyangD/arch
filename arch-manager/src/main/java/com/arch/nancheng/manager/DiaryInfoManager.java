package com.arch.nancheng.manager;

import com.arch.nancheng.domain.diary.DiaryInfoDO;
import com.arch.nancheng.domain.diary.DiaryInfoRequestVO;
import com.arch.nancheng.domain.diary.DiaryInfoVO;
import com.arch.nancheng.domain.diary.DiaryZipItem;
import com.arch.nancheng.domain.diary.UserDiarySummaryVO;

import java.io.OutputStream;
import java.util.List;

/**
 * 发掘日记 Manager 接口
 * <p>为上层 service 提供日记数据的持久化与查询能力。</p>
 */
public interface DiaryInfoManager {

    /**
     * 保存新增的发掘日记
     * <p>将请求 VO 转换为 DO，补齐插入/更新时间与删除标志、置「保存」状态后落库。</p>
     *
     * @param requestVO 日记新增请求对象（userCode 由登录会话填充，diaryDate/content 为业务字段）
     * @return 新写入的日记主键（DB_ID）
     */
    String saveDiaryInfo(DiaryInfoRequestVO requestVO);

    /**
     * 根据主键查询日记（含归属与删除标志），用于编辑前校验与保留归属。
     *
     * @param dbId 日记主键
     * @return 日记 DO；不存在返回 null
     */
    DiaryInfoDO selectDiaryById(String dbId);

    /**
     * 根据主键查询单篇日记详情（LEFT JOIN user_info 取姓名），用于日记审核详情页。
     *
     * @param dbId 日记主键
     * @return 日记详情 VO（含 userName）；不存在返回 null
     */
    DiaryInfoVO selectDiaryDetailById(String dbId);

    /**
     * 更新已有日记（仅写入调用方设置的字段，MyBatis-Plus 默认忽略 null 字段）。
     *
     * @param diaryInfoDO 已置好待更新字段的日记 DO
     */
    void updateDiaryInfo(DiaryInfoDO diaryInfoDO);

    /**
     * 分页查询所有用户及其日记总量
     * <p>查询逻辑见 DiaryInfoMapper.xml 的 selectUserDiarySummaryPaged。</p>
     *
     * @param offset        偏移量，等于 (pageNum - 1) * pageSize
     * @param size          每页数量
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户，实现数据隔离）
     * @return 用户日记总量汇总列表
     */
    List<UserDiarySummaryVO> selectUserDiarySummaryPaged(long offset, long size, List<String> visibleCodes);

    /**
     * 统计参与日记汇总的用户总数（未删除且状态正常）
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户）
     * @return 总记录数
     */
    long countUsers(List<String> visibleCodes);

    /**
     * 查询指定用户的全部日记（排除已删除，按日记日期倒序），供 Word 导出使用
     *
     * @param userCode 用户编码
     * @return 日记列表（含 userName 派生字段）
     */
    List<DiaryInfoVO> selectDiaryByUser(String userCode);

    /**
     * 分页查询指定用户的日记列表
     * <p>查询逻辑见 DiaryInfoMapper.xml 的 selectDiaryPageByUser。</p>
     *
     * @param userCode 用户编码
     * @param offset   偏移量，等于 (pageNum - 1) * pageSize
     * @param size     每页数量
     * @return 日记列表（含 userName 派生字段）
     */
    List<DiaryInfoVO> selectDiaryPageByUser(String userCode, long offset, long size);

    /**
     * 统计指定用户的日记总数（逻辑删除的不计入）
     *
     * @param userCode 用户编码
     * @return 日记总数
     */
    long countDiaryByUser(String userCode);

    /**
     * 查询全部用户及其日记总量（不含分页），供"探方日记列表"批量导出 ZIP 使用。
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户，实现数据隔离）
     * @return 用户日记总量汇总列表
     */
    List<UserDiarySummaryVO> selectAllUserDiarySummary(List<String> visibleCodes);

    /**
     * 将多个日记文档条目写入 ZIP 输出流。
     * <p>条目名冲突时自动追加序号；使用 UTF-8 编码保证中文条目名正确。</p>
     *
     * @param items 日记 ZIP 条目列表（entryName + 文档字节内容）
     * @param out   目标输出流（调用方负责 flush/close）
     */
    void writeDiaryZip(List<DiaryZipItem> items, OutputStream out);
}
