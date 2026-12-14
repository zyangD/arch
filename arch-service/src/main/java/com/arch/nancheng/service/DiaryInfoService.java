package com.arch.nancheng.service;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.diary.DiaryInfoRequestVO;
import com.arch.nancheng.domain.diary.DiaryInfoVO;
import com.arch.nancheng.domain.diary.UserDiarySummaryVO;

import org.springframework.web.multipart.MultipartFile;

import java.io.OutputStream;
import java.util.List;

/**
 * 发掘日记 Service 接口
 */
public interface DiaryInfoService {

    /**
     * 新增发掘日记
     *
     * @param requestVO 日记新增请求对象（userCode 由登录会话填充）
     */
    void addDiary(DiaryInfoRequestVO requestVO);

    /**
     * 保存并提交日记审核
     * <p>先以「保存」状态落库，再启动日记审批流（组长 → 指导老师 → 领队，按申请人角色动态推导）；
     * 申请人若为顶层（领队）无上级审批人时，由审批引擎直接置为已通过。</p>
     *
     * @param requestVO  日记新增请求对象（userCode 由登录会话填充）
     * @param currentUser 当前登录用户（作为申请人）
     * @return 新写入的日记主键（DB_ID）
     */
    String submitDiaryForApproval(DiaryInfoRequestVO requestVO, com.arch.nancheng.domain.user.UserInfoDO currentUser);

    /**
     * 新增页（跳转页）保存日记：7 个模块文本 + 最多 3 张图片附件。
     * <p>各模块完整内容写入独立列；DIARY_CONTENT 写入拼接摘要以兼容既有列表/导出。
     * submit=true 时在落库后发起审批流。</p>
     *
     * @param requestVO  含 7 个模块字段的日记请求
     * @param images     最多 3 张图片（可为空）
     * @param currentUser 当前登录用户
     * @param submit     是否提交审批（false=仅保存）
     * @return 新写入的日记主键（DB_ID）
     */
    String saveDiaryDetailed(DiaryInfoRequestVO requestVO, List<MultipartFile> images,
                             com.arch.nancheng.domain.user.UserInfoDO currentUser, boolean submit);

    /**
     * 读取日记图片附件字节，供在线预览接口使用。
     *
     * @param fileName 存储文件名（仅允许简单文件名，拒绝路径穿越）
     * @return 文件字节数组
     */
    byte[] loadDiaryImage(String fileName);

    /**
     * 根据主键查询单篇日记详情（含 userName），用于日记审核详情页。
     *
     * @param dbId 日记主键
     * @return 日记详情 VO；不存在返回 null
     */
    com.arch.nancheng.domain.diary.DiaryInfoVO selectDiaryDetailById(String dbId);

    /**
     * 编辑（更新）发掘日记
     * <p>仅更新日记日期与内容，保留归属与创建时间；学生仅可编辑本人日记，领队可编辑全部。</p>
     *
     * @param requestVO  日记更新请求（dbId 必填，diaryDate/content 为待更新字段）
     * @param currentUser 当前登录用户（用于数据隔离权限校验）
     */
    void updateDiary(DiaryInfoRequestVO requestVO, com.arch.nancheng.domain.user.UserInfoDO currentUser);

    /**
     * 分页查询所有用户及其日记总量
     * <p>在 service 层完成分页逻辑：校验分页参数、计算偏移量、查询当前页数据与总记录数，并组装为分页结果。</p>
     *
     * @param pageNum       页码（从 1 开始）
     * @param pageSize      每页数量
     * @param visibleCodes  可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户，实现数据隔离）
     * @return 分页结果，list 元素为用户日记总量汇总（userCode/userName/role/diaryCount/latestDiaryDate）
     */
    PageResult<UserDiarySummaryVO> selectUserDiarySummaryPaged(long pageNum, long pageSize, List<String> visibleCodes);

    /**
     * 查询指定用户的全部日记（排除已删除，按日期倒序），供 Word 导出
     *
     * @param userCode 用户编码，必填（对应 user_info.USER_CODE）
     * @return 日记列表（含 userName 派生字段）
     */
    List<DiaryInfoVO> selectDiaryByUser(String userCode);

    /**
     * 分页查询指定用户的日记列表
     * <p>在 service 层完成分页逻辑，按日记日期倒序返回，供"用户的日记页面"展示。</p>
     *
     * @param userCode 用户编码，必填（对应 user_info.USER_CODE）
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页数量
     * @return 分页结果，list 元素为日记记录（含 userName 派生字段）
     */
    PageResult<DiaryInfoVO> selectDiaryPageByUser(String userCode, long pageNum, long pageSize);

    /**
     * 查询全部用户及其日记总量（不含分页），供"探方日记列表"批量导出判断是否为空。
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；非空时仅统计集合内用户，实现数据隔离）
     * @return 用户日记总量汇总列表
     */
    List<UserDiarySummaryVO> selectAllUserDiarySummary(List<String> visibleCodes);

    /**
     * 将"探方日记列表"中所有用户的日记批量导出为 ZIP 压缩包。
     * <p>每位用户生成一个 Word 文档（按日期归档日记内容），打包为一个压缩包写入输出流。
     * visibleCodes 非空时仅导出集合内用户的日记，实现数据隔离。</p>
     *
     * @param visibleCodes 可见用户编码集合（本人 + 全部下级；领队传全部、其余传可见集合）
     * @param out          目标输出流（调用方负责 flush/close）
     */
    void exportSquareDiaryZip(List<String> visibleCodes, OutputStream out);
}
