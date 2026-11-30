package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.diary.DiaryInfoMapper;
import com.arch.nancheng.domain.diary.DiaryInfoDO;
import com.arch.nancheng.domain.diary.DiaryInfoRequestVO;
import com.arch.nancheng.domain.diary.DiaryInfoVO;
import com.arch.nancheng.domain.diary.DiaryZipItem;
import com.arch.nancheng.domain.diary.UserDiarySummaryVO;
import com.arch.nancheng.manager.DiaryInfoManager;
import com.arch.nancheng.manager.assembles.DiaryInfoManagerAssembles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 发掘日记 Manager 实现类
 * <p>通过注入 dao 层的 {@link DiaryInfoMapper} 完成日记数据持久化与查询，为上层 service 提供能力。</p>
 */
@Component
public class DiaryInfoManagerImpl implements DiaryInfoManager {

    /**
     * 发掘日记 Mapper，由 dao 层提供
     */
    @Autowired
    private DiaryInfoMapper diaryInfoMapper;

    /**
     * 保存新增的发掘日记
     * <p>将请求 VO 转换为 DO，补齐插入/更新时间与删除标志、置「保存」状态后，交由 MyBatis-Plus BaseMapper 插入落库。</p>
     *
     * @param requestVO 日记新增请求对象（userCode 由登录会话填充）
     * @return 新写入的日记主键（DB_ID）
     */
    @Override
    public String saveDiaryInfo(DiaryInfoRequestVO requestVO) {
        DiaryInfoDO diaryInfoDO = DiaryInfoManagerAssembles.convertToDiaryInfoDO(requestVO);
        Date now = new Date();
        diaryInfoDO.setCreateTime(now);
        diaryInfoDO.setUpdateTime(now);
        diaryInfoDO.setDeleteFlag(false);
        // 新增即落为「保存」状态（状态 0），“提交并审核”时由审批引擎更新为审核中
        diaryInfoDO.setStatus(com.arch.nancheng.common.enums.ApprovalStatusEnum.DRAFT.getCode());
        diaryInfoMapper.insert(diaryInfoDO);
        return diaryInfoDO.getDbId();
    }

    /**
     * 根据主键查询日记（含归属与删除标志），用于编辑前校验与保留归属。
     *
     * @param dbId 日记主键
     * @return 日记 DO；不存在返回 null
     */
    @Override
    public DiaryInfoDO selectDiaryById(String dbId) {
        return diaryInfoMapper.selectById(dbId);
    }

    /**
     * 根据主键查询单篇日记详情（LEFT JOIN user_info 取姓名），用于日记审核详情页。
     *
     * @param dbId 日记主键
     * @return 日记详情 VO（含 userName）；不存在返回 null
     */
    @Override
    public DiaryInfoVO selectDiaryDetailById(String dbId) {
        return diaryInfoMapper.selectDiaryDetailById(dbId);
    }

    /**
     * 更新已有日记（仅写入调用方设置的字段，MyBatis-Plus 默认忽略 null 字段）。
     *
     * @param diaryInfoDO 已置好待更新字段的日记 DO
     */
    @Override
    public void updateDiaryInfo(DiaryInfoDO diaryInfoDO) {
        diaryInfoMapper.updateById(diaryInfoDO);
    }

    /**
     * 分页查询所有用户及其日记总量
     * <p>直接委托给 mapper 的手写联表聚合查询。</p>
     *
     * @param offset 偏移量
     * @param size   每页数量
     * @return 用户日记总量汇总列表
     */
    @Override
    public List<UserDiarySummaryVO> selectUserDiarySummaryPaged(long offset, long size, List<String> visibleCodes) {
        return diaryInfoMapper.selectUserDiarySummaryPaged(offset, size, visibleCodes);
    }

    /**
     * 统计参与日记汇总的用户总数
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户）
     * @return 总记录数
     */
    @Override
    public long countUsers(List<String> visibleCodes) {
        return diaryInfoMapper.countUsers(visibleCodes);
    }

    /**
     * 查询指定用户的全部日记（排除已删除，按日记日期倒序），供 Word 导出使用
     *
     * @param userCode 用户编码
     * @return 日记列表（含 userName 派生字段）
     */
    @Override
    public List<DiaryInfoVO> selectDiaryByUser(String userCode) {
        return diaryInfoMapper.selectDiaryByUser(userCode);
    }

    /**
     * 分页查询指定用户的日记列表
     * <p>直接委托给 mapper 的手写联表分页查询。</p>
     *
     * @param userCode 用户编码
     * @param offset   偏移量
     * @param size     每页数量
     * @return 日记列表（含 userName 派生字段）
     */
    @Override
    public List<DiaryInfoVO> selectDiaryPageByUser(String userCode, long offset, long size) {
        return diaryInfoMapper.selectDiaryPageByUser(userCode, offset, size);
    }

    /**
     * 统计指定用户的日记总数
     *
     * @param userCode 用户编码
     * @return 日记总数
     */
    @Override
    public long countDiaryByUser(String userCode) {
        return diaryInfoMapper.countDiaryByUser(userCode);
    }

    /**
     * 查询全部用户及其日记总量（不含分页），供"探方日记列表"批量导出使用。
     *
     * @param userCode 用户编码（非空时仅统计该用户）
     * @return 用户日记总量汇总列表
     */
    @Override
    public List<UserDiarySummaryVO> selectAllUserDiarySummary(List<String> visibleCodes) {
        return diaryInfoMapper.selectAllUserDiarySummary(visibleCodes);
    }

    /**
     * 将多个日记文档条目写入 ZIP 输出流。
     * <p>条目名冲突时自动追加序号；使用 UTF-8 编码保证中文条目名正确。调用方负责 flush/close。</p>
     *
     * @param items 日记 ZIP 条目列表
     * @param out   目标输出流
     */
    @Override
    public void writeDiaryZip(List<DiaryZipItem> items, OutputStream out) {
        if (items == null || items.isEmpty()) {
            return;
        }
        // 记录已使用的条目名，避免同名文档相互覆盖
        Set<String> usedEntries = new HashSet<>();
        ZipOutputStream zos = new ZipOutputStream(out, StandardCharsets.UTF_8);
        try {
            for (DiaryZipItem item : items) {
                if (item == null || item.getContent() == null || item.getContent().length == 0) {
                    continue;
                }
                String entryName = uniqueDiaryEntryName(usedEntries, item.getEntryName());
                zos.putNextEntry(new ZipEntry(entryName));
                zos.write(item.getContent());
                zos.closeEntry();
            }
            zos.finish();
            zos.flush();
        } catch (IOException e) {
            throw new RuntimeException("生成探方日记压缩包失败", e);
        }
    }

    /**
     * 保证 ZIP 条目名在压缩包内唯一：若已存在，则在末段文件名后追加 "_序号"。
     */
    private String uniqueDiaryEntryName(Set<String> used, String entryName) {
        if (entryName == null || entryName.trim().isEmpty()) {
            entryName = "diary.docx";
        }
        if (used.add(entryName)) {
            return entryName;
        }
        int dot = entryName.lastIndexOf('.');
        String base = dot > 0 ? entryName.substring(0, dot) : entryName;
        String ext = dot > 0 ? entryName.substring(dot) : "";
        int idx = 1;
        String candidate;
        do {
            candidate = base + "_" + idx + ext;
            idx++;
        } while (!used.add(candidate));
        return candidate;
    }
}
