package com.arch.nancheng.web;

import com.arch.nancheng.common.enums.RelicAttachmentTypeEnum;
import com.arch.nancheng.common.enums.ResultCodeEnum;
import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.relic.PotteryPatternVO;
import com.arch.nancheng.domain.relic.RelicAttachmentDO;
import com.arch.nancheng.domain.relic.RelicInfoDetailVO;
import com.arch.nancheng.domain.relic.RelicInfoRequestVO;
import com.arch.nancheng.domain.relic.RelicInfoVO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightRequestVO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightVO;
import com.arch.nancheng.domain.relic.RelicPotteryCountRequestVO;
import com.arch.nancheng.domain.relic.RelicPotteryCountVO;
import com.arch.nancheng.domain.relic.RelicPotteryTypeRequestVO;
import com.arch.nancheng.domain.relic.RelicPotteryTypeVO;
import com.arch.nancheng.domain.relic.RelicArtifactVO;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalVO;
import com.arch.nancheng.domain.relic.RelicArtifactCardVO;
import com.arch.nancheng.domain.relic.RelicBrickTileRequestVO;
import com.arch.nancheng.domain.relic.RelicBrickTileVO;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.service.RelicInfoService;
import com.arch.nancheng.service.RelicStatSignatureService;
import com.arch.nancheng.service.RelicPotteryWeightService;
import com.arch.nancheng.service.RelicPotteryCountService;
import com.arch.nancheng.service.RelicPotteryTypeService;
import com.arch.nancheng.service.RelicArtifactService;
import com.arch.nancheng.service.RelicBoneAppraisalService;
import com.arch.nancheng.service.RelicArtifactCardService;
import com.arch.nancheng.service.RelicBrickTileService;
import com.arch.nancheng.service.DataPermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;

import java.io.ByteArrayOutputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 遗迹控制器类
 * <p>
 * 对外提供遗迹相关的查询与新增接口，所有请求统一由 {@link RelicInfoService} 完成业务处理。
 * </p>
 */
@RestController
@RequestMapping("/relic")
public class RelicController {

    /**
     * 遗迹信息服务，负责遗迹数据的业务处理
     */
    @Autowired
    private RelicInfoService relicInfoService;

    /** 瓦片/砖块统计表服务 */
    @Autowired
    private RelicBrickTileService relicBrickTileService;

    /**
     * 陶片重量统计表服务，负责重量数据与纹饰字典的业务处理
     */
    @Autowired
    private RelicPotteryWeightService relicPotteryWeightService;

    /**
     * 陶片数量统计表服务，负责数量数据与动态纹饰行的业务处理
     */
    @Autowired
    private RelicPotteryCountService relicPotteryCountService;

    /**
     * 器型统计表服务，负责器型数据与动态器型行的业务处理
     */
    @Autowired
    private RelicPotteryTypeService relicPotteryTypeService;

    /**
     * 出土器物登记表服务，负责器物行式清单数据业务处理
     */
    @Autowired
    private RelicArtifactService relicArtifactService;

    /**
     * 兽骨鉴定表服务，负责兽骨行式清单数据业务处理
     */
    @Autowired
    private RelicBoneAppraisalService relicBoneAppraisalService;

    /** 器物卡片服务，负责器物卡片行式清单数据业务处理 */
    @Autowired
    private RelicArtifactCardService relicArtifactCardService;

    @Autowired
    private DataPermissionService dataPermissionService;

    /** 统计表导入签名信息服务（统计人/填表时间/审核人） */
    @Autowired
    private RelicStatSignatureService relicStatSignatureService;

    /**
     * 请求级会话（Spring 注入请求作用域代理，按当前请求解析），供编辑权限守卫读取当前登录用户。
     */
    @Autowired
    private HttpSession session;

    /**
     * 分页查询所有遗迹数据
     * <p>通过页码与每页数量进行分页查询，返回分页结果（含当前页数据与总记录数）。
     * 支持按遗迹名称 / 年代 / 遗迹编号模糊检索（条件为空时忽略）。</p>
     *
     * @param pageNum    页码，默认 1
     * @param pageSize   每页数量，默认 10
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @return 遗迹信息分页结果
     */
    @GetMapping("/listPage")
    public PageResult<RelicInfoVO> selectAllPaged(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                                  @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                                  @RequestParam(value = "relicName", required = false) String relicName,
                                                  @RequestParam(value = "era", required = false) String era,
                                                  @RequestParam(value = "relicCode", required = false) String relicCode,
                                                  @RequestParam(value = "leaderName", required = false) String leaderName,
                                                  @RequestParam(value = "trenchCode", required = false) String trenchCode,
                                                  @RequestParam(value = "status", required = false) Integer status,
                                                  HttpSession session) {
        // 数据隔离：学生仅查本人负责的探方所属的遗迹；领队查全部
        return relicInfoService.selectAllPaged(pageNum, pageSize, session, relicName, era, relicCode, leaderName, trenchCode, status);
    }

    /**
     * 导出遗迹数据（Excel）
     * <p>根据筛选条件查询全部遗迹（无分页），返回遗迹 VO 列表，由前端生成 Excel 文件
     * （导出字段不含"发掘方式"）。学生角色自动隔离为本人名下数据。</p>
     *
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 遗迹信息 VO 列表（由全局响应切面包装为 Result.success(data)）
     */
    @GetMapping("/exportData")
    public List<RelicInfoVO> exportData(@RequestParam(value = "relicName", required = false) String relicName,
                                        @RequestParam(value = "era", required = false) String era,
                                        @RequestParam(value = "relicCode", required = false) String relicCode,
                                        @RequestParam(value = "leaderName", required = false) String leaderName,
                                        @RequestParam(value = "trenchCode", required = false) String trenchCode,
                                        HttpSession session) {
        return relicInfoService.exportData(relicName, era, relicCode, leaderName, trenchCode, session);
    }

    /**
     * 组合导出（遗迹基本信息 + 附件）
     * <p>将"原导出按钮的遗迹基本信息 Excel"与"各遗迹附件"合并为单个 ZIP 下载：
     * 压缩包顶层为 Excel 文件「遗迹数据_YYYYMMDD.xls」（不含"发掘方式"列）；
     * 其下为各遗迹附件，目录结构沿用单独导出附件的 {@code 遗迹编号/附件类型中文名/文件名} 两级目录。</p>
     * <p>返回 {@link ResponseEntity}{@code <byte[]>}：若遗迹数据与附件均为空，返回 JSON 提示而非空包；
     * 若部分附件磁盘文件缺失被跳过，附 {@code X-Export-Skipped} 头。采用 ResponseEntity 而非直接写响应，
     * 以避免 {@code @RestController} 下全局响应切面把 {@code void} 返回二次包装成 {@code Result} 时与 {@code application/zip} 冲突。</p>
     *
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 压缩包字节流（或空数据时的 JSON 提示）
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCombined(@RequestParam(value = "relicName", required = false) String relicName,
                              @RequestParam(value = "era", required = false) String era,
                              @RequestParam(value = "relicCode", required = false) String relicCode,
                              @RequestParam(value = "leaderName", required = false) String leaderName,
                              @RequestParam(value = "trenchCode", required = false) String trenchCode,
                              HttpSession session) {
        // 1. 查询符合条件的遗迹基本信息与附件（均按会话角色隔离）
        List<RelicInfoVO> relics = relicInfoService.exportData(relicName, era, relicCode, leaderName, trenchCode, session);
        List<RelicAttachmentDO> attachments = relicInfoService.listExportAttachments(relicName, era, relicCode, leaderName, trenchCode, session);
        // 2. 两者皆为空时返回 JSON 提示（前端据此弹窗，而非下载空包）
        if ((relics == null || relics.isEmpty()) && (attachments == null || attachments.isEmpty())) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"当前筛选条件下没有可导出的遗迹数据\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        // 3. 先在内存缓冲中打包为 ZIP，再作为字节流返回（返回 ResponseEntity<byte[]> 可避免被全局响应切面把 void 返回二次包装成 Result 而与 application/zip 冲突）
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int written = relicInfoService.exportCombinedZip(relics, attachments, baos);
        // 4. 组装 ZIP 下载响应（文件名含导出日期 YYYYMMDD）
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf("application/zip"));
        String dateStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
        headers.setContentDispositionFormData("attachment", encodeFileName("遗迹数据导出_" + dateStr + ".zip"));
        // 若部分附件文件缺失被跳过，附带头信息便于前端提示用户
        int totalAtt = (attachments == null ? 0 : attachments.size());
        int skipped = totalAtt - written;
        if (skipped > 0) {
            headers.set("X-Export-Skipped", String.valueOf(skipped));
        }
        return new ResponseEntity<>(baos.toByteArray(), headers, HttpStatus.OK);
    }

    /**
     * 导出遗迹附件（领队角色可用）
     * <p>根据筛选条件查询全部遗迹附件，并打包为 ZIP 下载：压缩包内以「遗迹编号」为一级文件夹，
     * 再以「附件类型中文名」为二级文件夹分类存放原始文件。学生角色仅能导出本人名下探方所属遗迹的附件。</p>
     * <p>返回 {@link ResponseEntity}{@code <byte[]>}：无数据 / 全部文件缺失时返回 JSON 提示而非空文件或坏包；
     * 部分文件缺失被跳过则附 {@code X-Export-Skipped} 头。采用 ResponseEntity 以避免全局响应切面冲突。</p>
     *
     * @param relicName  遗迹名称（模糊检索，可空）
     * @param era        年代（模糊检索，可空）
     * @param relicCode  遗迹编号（模糊检索，可空）
     * @param session    会话（用于角色数据隔离）
     * @return 压缩包字节流（或空数据时的 JSON 提示）
     */
    @GetMapping("/exportAttachments")
    public ResponseEntity<byte[]> exportAttachments(@RequestParam(value = "relicName", required = false) String relicName,
                                  @RequestParam(value = "era", required = false) String era,
                                  @RequestParam(value = "relicCode", required = false) String relicCode,
                                  @RequestParam(value = "leaderName", required = false) String leaderName,
                                  @RequestParam(value = "trenchCode", required = false) String trenchCode,
                                  HttpSession session) {
        // 1. 先查询符合条件的附件（兼做数据隔离与空数据判定）
        List<RelicAttachmentDO> attachments = relicInfoService.listExportAttachments(relicName, era, relicCode, leaderName, trenchCode, session);
        HttpHeaders headers = new HttpHeaders();
        // 2. 无数据 / 全部文件缺失时返回 JSON 提示（前端据此弹窗，而非下载空文件或坏包）
        if (attachments == null || attachments.isEmpty()) {
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"当前筛选条件下没有可导出的遗迹附件\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        // 3. 先在内存缓冲中打包为 ZIP，确认有实际条目后再作为字节流返回
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int written = relicInfoService.exportAttachmentsZip(attachments, baos);
        if (written == 0) {
            headers.setContentType(MediaType.APPLICATION_JSON);
            String msg = "{\"success\":false,\"message\":\"当前筛选条件下没有可导出的遗迹附件文件（相关文件可能已从磁盘移除）\"}";
            return new ResponseEntity<>(msg.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        }
        // 4. 组装 ZIP 下载响应（文件名含导出日期 YYYYMMDD）
        headers.setContentType(MediaType.valueOf("application/zip"));
        String dateStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
        headers.setContentDispositionFormData("attachment", encodeFileName("遗迹附件_" + dateStr + ".zip"));
        // 若部分附件文件缺失被跳过，附带头信息便于前端提示用户
        int skipped = attachments.size() - written;
        if (skipped > 0) {
            headers.set("X-Export-Skipped", String.valueOf(skipped));
        }
        return new ResponseEntity<>(baos.toByteArray(), headers, HttpStatus.OK);
    }

    /**
     * 新增遗迹信息
     * <p>通过请求体接收遗迹基本信息，完成数据校验与新增保存。</p>
     *
     * @param requestVO 遗迹新增请求对象，必填字段：relicCode（遗迹编号）、trenchCode（探方编号）
     * @return 操作成功提示
     */
    @PostMapping("/addRelicInfo")
    public String addRelicInfo(@RequestBody RelicInfoRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByTrenchCode(session, requestVO.getTrenchCode());
        relicInfoService.addRelicInfo(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 根据主键更新遗迹信息
     * <p>通过请求体接收遗迹基本信息（必填 dbId）与业务字段，完成数据校验后按主键更新遗迹记录。</p>
     *
     * @param requestVO 遗迹修改请求对象，必填字段：dbId（遗迹主键）、relicCode、trenchCode
     * @return 操作成功提示
     */
    @PostMapping("/updateRelicInfo")
    public String updateRelicInfo(@RequestBody RelicInfoRequestVO requestVO) {
        // 按遗迹编号校验归属与审批状态（审批中/终审中禁止修改），trenchCode 仅用于数据归属判定时回退
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        relicInfoService.updateRelicInfo(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 逻辑删除遗迹信息
     * <p>按遗迹主键删除，删除前校验当前用户对遗迹的编辑权限与审批状态锁
     * （与编辑同口径：初审中/终审中/已通过仅领队可删，学生/组长仅可删本人负责的遗迹）。
     * 采用逻辑删除（删除标志置 1），数据保留便于审计与恢复。</p>
     *
     * @param dbId 遗迹主键
     * @return 操作成功提示
     */
    @PostMapping("/deleteRelicInfo")
    public String deleteRelicInfo(@RequestParam("dbId") String dbId) {
        dataPermissionService.assertCanEditRelicByDbId(session, dbId);
        relicInfoService.deleteRelicInfo(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 根据遗迹主键查询遗迹完整详情
     * <p>包含遗迹基本信息（含关联探方派生的工作区域/负责人）与附件信息，供遗迹编辑页加载使用。</p>
     *
     * @param dbId 遗迹主键（列表页"编辑"按钮传入）
     * @return 遗迹详情 VO，若主键不存在则基本信息为 null
     */
    @GetMapping("/selectDetailByDbId")
    public RelicInfoDetailVO selectDetailByDbId(@RequestParam("dbId") String dbId) {
        return relicInfoService.selectDetailByDbId(dbId);
    }

    /**
     * 上传遗迹附件
     * <p>接收附件文件（multipart/form-data），按遗迹编号与文件类型落盘保存并登记附件记录。</p>
     *
     * @param relicCode 遗迹编号，如 H01
     * @param fileType  文件类型（1~12，见 RelicAttachmentTypeEnum）
     * @param subType   附件子分类（可选）：照片 fileType=9 为发掘阶段 1~5；绘图 fileType=10 为 1=电子版、2=扫描版；其余类型不允许携带
     * @param file      上传的文件
     */
    @PostMapping("/uploadAttachment")
    public void uploadAttachment(@RequestParam("relicCode") String relicCode,
                                 @RequestParam("fileType") Integer fileType,
                                 @RequestParam(value = "subType", required = false) Integer subType,
                                 @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicInfoService.uploadAttachment(relicCode, fileType, subType, file);
    }

    /**
     * 删除遗迹附件
     * <p>根据附件主键，将磁盘文件重命名标记（文件名后缀加"已删除"），并将附件记录逻辑删除（删除标志位置为 1）。</p>
     *
     * @param dbId 附件主键
     */
    @PostMapping("/deleteAttachment")
    public void deleteAttachment(@RequestParam("dbId") String dbId) {
        dataPermissionService.assertCanEditRelicByDbId(session, dbId);
        relicInfoService.deleteAttachment(dbId);
    }

    /* ==================== 陶片重量统计表（遗迹级交叉统计矩阵，单位：克） ==================== */

    /**
     * 查询某遗迹下的全部陶片重量统计记录
     * <p>返回长表记录（一行 = 一个非空交叉单元），由前端聚合成交叉矩阵展示。</p>
     *
     * @param relicCode 遗迹编号
     * @return 重量统计记录列表
     */
    @GetMapping("/listPotteryWeight")
    public List<RelicPotteryWeightVO> listPotteryWeight(@RequestParam("relicCode") String relicCode) {
        return relicPotteryWeightService.listByRelicCode(relicCode);
    }

    /**
     * 查询某遗迹某层位下的陶片重量统计记录
     *
     * @param relicCode 遗迹编号
     * @param layerName 层位，空字符串表示未分层
     * @return 重量统计记录列表
     */
    @GetMapping("/listPotteryWeightByLayer")
    public List<RelicPotteryWeightVO> listPotteryWeightByLayer(@RequestParam("relicCode") String relicCode,
                                                                @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return relicPotteryWeightService.listByRelicCodeAndLayer(relicCode, layerName);
    }

    /**
     * 查询陶片纹饰字典（全部未删除项，按排序号升序）
     *
     * @return 纹饰字典列表
     */
    @GetMapping("/listPotteryPatterns")
    public List<PotteryPatternVO> listPotteryPatterns() {
        return relicPotteryWeightService.listPatterns();
    }

    /**
     * 查询某遗迹的纹饰行清单（矩阵的行集合与行序）
     * <p>
     * ★ 行清单是行集合与行序的唯一真相：剪贴板导入时按剪贴板中纹饰的出现顺序自动写入，
     * 不再由固定字典控制。行清单表未建时返回空数组，前端自动退化为按数据出现顺序渲染。
     * </p>
     *
     * @param relicCode 遗迹编号
     * @return 纹饰名称列表（按行序升序）
     */
    @GetMapping("/listPotteryPatternRows")
    public List<String> listPotteryPatternRows(@RequestParam("relicCode") String relicCode,
                                               @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return relicPotteryWeightService.listPatternRows(relicCode, layerName);
    }

    /** 查询某遗迹陶片重量统计表已录入的全部层位（去重，升序） */
    @GetMapping("/listPotteryWeightLayers")
    public List<String> listPotteryWeightLayers(@RequestParam("relicCode") String relicCode) {
        return relicPotteryWeightService.listLayers(relicCode);
    }

    /**
     * 手工删除一个纹饰行（同时清除该纹饰的重量数据）
     *
     * @param relicCode   遗迹编号
     * @param patternName 纹饰名称
     * @return 操作成功提示
     */
    @PostMapping("/deletePotteryPatternRow")
    public String deletePotteryPatternRow(@RequestParam("relicCode") String relicCode,
                                          @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName,
                                          @RequestParam("patternName") String patternName) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicPotteryWeightService.deletePatternRow(relicCode, layerName, patternName);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 导入「陶片重量统计表」Word 附件中的表格
     * <p>
     * ★ 输入是<b>附件文件</b>（.docx）而不是剪贴板文本：后端把文档里的表格按
     * 「Excel 复制到剪贴板」的语义展开合并单元格后转成 TSV 返回，
     * 前端再用同一套固定列模型解析 ——
     * <b>纹饰行由文档决定，列固定不变</b>。
     * </p>
     * <p>导入的同时把原件存档为该遗迹的「陶片重量统计表」附件（FILE_TYPE=5）。</p>
     *
     * @param relicCode 遗迹编号
     * @param file      上传的 Word 文件
     * @return 表格文本（TSV）
     */
    @PostMapping("/importPotteryWeightDocx")
    public String importPotteryWeightDocx(@RequestParam("relicCode") String relicCode,
                                           @RequestParam("file") MultipartFile file,
                                           @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        // 先解析：解析失败不产生附件残留
        String tsv = relicPotteryWeightService.parseDocxTable(file);
        // 记录文档下方的统计人/填表时间/审核人，供下载统计表回填
        relicStatSignatureService.saveFromDocx(relicCode, RelicAttachmentTypeEnum.POTTERY_WEIGHT.getCode(), layerName, file);
        // 原件存档为「陶片重量统计表」附件
        relicInfoService.replaceAttachment(relicCode, RelicAttachmentTypeEnum.POTTERY_WEIGHT.getCode(), file);
        return tsv;
    }

    /**
     * 保存单格陶片重量数据
     * <p>手工编辑矩阵单元格时调用；dbId 为空走新增，非空走按主键更新。</p>
     *
     * @param requestVO 重量数据请求对象（必填 relicCode）
     * @return 操作成功提示
     */
    @PostMapping("/addPotteryWeight")
    public String addPotteryWeight(@RequestBody RelicPotteryWeightRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        relicPotteryWeightService.savePotteryWeight(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 批量导入陶片重量数据（Excel 粘贴场景）
     * <p>整个批次在同一事务内完成，失败整体回滚。</p>
     *
     * @param requestVO 批量导入请求对象（必填 relicCode）
     * @return 操作成功提示
     */
    @PostMapping("/addPotteryWeightBatch")
    public String addPotteryWeightBatch(@RequestBody RelicPotteryWeightRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        int n = relicPotteryWeightService.importPotteryWeightBatch(requestVO);
        return "成功导入 " + n + " 条数据";
    }

    /**
     * 按主键删除单格陶片重量数据
     * <p>dbId 为陶片重量记录的主键，需先反查其所属遗迹再做权限判定。</p>
     *
     * @param dbId 重量记录主键
     * @return 操作成功提示
     */
    @PostMapping("/deletePotteryWeight")
    public String deletePotteryWeight(@RequestParam("dbId") String dbId) {
        String relicCode = relicPotteryWeightService.getRelicCodeByDbId(dbId);
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicPotteryWeightService.deletePotteryWeight(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 下载「陶片重量统计表」空白 Word 模板
     * <p>模板以工程内置的 pottery-weight-template.docx 为底稿，表格内容为空，
     * 仅自动填入发掘年度、探方号、单位号、统计人与填表时间；
     * 文件名中的遗迹编号取当前遗迹编号。</p>
     *
     * @param relicCode 遗迹编号
     * @return 文件下载响应（含 .docx 字节流与下载头）
     */
    @GetMapping("/downloadPotteryWeightTemplate")
    public ResponseEntity<byte[]> downloadPotteryWeightTemplate(@RequestParam("relicCode") String relicCode) {
        // 下载为只读操作，按可见范围校验（只读角色亦可导出其可见范围内的数据）
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicPotteryWeightService.exportTemplateDocx(relicCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(relicCode + "陶片重量统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * 下载「陶片重量统计表」数据 Word 文档
     * <p>与空白模板同一底稿，样式完全一致，表格内填入该遗迹的重量统计矩阵与各汇总项。</p>
     *
     * @param relicCode 遗迹编号
     * @return 文件下载响应（含 .docx 字节流与下载头）
     */
    @GetMapping("/downloadPotteryWeightStat")
    public ResponseEntity<byte[]> downloadPotteryWeightStat(@RequestParam("relicCode") String relicCode,
                                                            @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        // 下载为只读操作，按可见范围校验（只读角色亦可导出其可见范围内的数据）
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicPotteryWeightService.exportStatDocx(relicCode, layerName, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        String dlName = resolveStatDownloadName(relicCode, RelicAttachmentTypeEnum.POTTERY_WEIGHT.getCode(), relicCode + layerSuffix(layerName) + "陶片重量统计表.docx");
        headers.setContentDispositionFormData("attachment", encodeFileName(dlName));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /* ==================== 陶片数量统计表（遗迹级交叉统计矩阵，单位：件） ==================== */

    /** 查询某遗迹下的全部陶片数量统计记录 */
    @GetMapping("/listPotteryCount")
    public List<RelicPotteryCountVO> listPotteryCount(@RequestParam("relicCode") String relicCode) {
        return relicPotteryCountService.listByRelicCode(relicCode);
    }

    /** 查询某遗迹某层位下的陶片数量统计记录 */
    @GetMapping("/listPotteryCountByLayer")
    public List<RelicPotteryCountVO> listPotteryCountByLayer(@RequestParam("relicCode") String relicCode,
                                                              @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return relicPotteryCountService.listByRelicCodeAndLayer(relicCode, layerName);
    }

    /**
     * 查询某遗迹的纹饰行清单（数量统计表的行集合与行序）
     * <p>行清单由文档导入时按文档中纹饰出现顺序写入；行清单表未建时返回空数组，
     * 前端退化为按数据出现顺序渲染。</p>
     */
    @GetMapping("/listPotteryCountPatternRows")
    public List<String> listPotteryCountPatternRows(@RequestParam("relicCode") String relicCode,
                                                    @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return relicPotteryCountService.listPatternRows(relicCode, layerName);
    }

    /** 查询某遗迹陶片数量统计表已录入的全部层位（去重，升序） */
    @GetMapping("/listPotteryCountLayers")
    public List<String> listPotteryCountLayers(@RequestParam("relicCode") String relicCode) {
        return relicPotteryCountService.listLayers(relicCode);
    }

    /** 手工删除一个纹饰行（同时清除该纹饰的数量数据） */
    @PostMapping("/deletePotteryCountPatternRow")
    public String deletePotteryCountPatternRow(@RequestParam("relicCode") String relicCode,
                                               @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName,
                                               @RequestParam("patternName") String patternName) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicPotteryCountService.deletePatternRow(relicCode, layerName, patternName);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /**
     * 导入「陶片数量统计表」Word 附件中的表格
     * <p>后端把文档表格按「Excel 复制到剪贴板」语义展开合并单元格后转成 TSV 返回，
     * 前端按固定列模型解析（纹饰行由文档决定，列固定）；同时把原件存档为
     * 「陶片数量统计」附件（FILE_TYPE=4）。</p>
     */
    @PostMapping("/importPotteryCountDocx")
    public String importPotteryCountDocx(@RequestParam("relicCode") String relicCode,
                                          @RequestParam("file") MultipartFile file,
                                          @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        String tsv = relicPotteryCountService.parseDocxTable(file);
        // 记录文档下方的统计人/填表时间/审核人，供下载统计表回填
        relicStatSignatureService.saveFromDocx(relicCode, RelicAttachmentTypeEnum.POTTERY_COUNT.getCode(), layerName, file);
        relicInfoService.replaceAttachment(relicCode, RelicAttachmentTypeEnum.POTTERY_COUNT.getCode(), file);
        return tsv;
    }

    /** 保存单格陶片数量数据（dbId 为空走新增，非空走更新） */
    @PostMapping("/addPotteryCount")
    public String addPotteryCount(@RequestBody RelicPotteryCountRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        relicPotteryCountService.savePotteryCount(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入陶片数量数据（Word 导入场景，整批同事务） */
    @PostMapping("/addPotteryCountBatch")
    public String addPotteryCountBatch(@RequestBody RelicPotteryCountRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        int n = relicPotteryCountService.importPotteryCountBatch(requestVO);
        return "成功导入 " + n + " 条数据";
    }

    /** 按主键删除单格陶片数量数据 */
    @PostMapping("/deletePotteryCount")
    public String deletePotteryCount(@RequestParam("dbId") String dbId) {
        String relicCode = relicPotteryCountService.getRelicCodeByDbId(dbId);
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicPotteryCountService.deletePotteryCount(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 下载「陶片数量统计表」空白 Word 模板 */
    @GetMapping("/downloadPotteryCountTemplate")
    public ResponseEntity<byte[]> downloadPotteryCountTemplate(@RequestParam("relicCode") String relicCode) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicPotteryCountService.exportTemplateDocx(relicCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(relicCode + "陶片数量统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 下载「陶片数量统计表」数据 Word 文档 */
    @GetMapping("/downloadPotteryCountStat")
    public ResponseEntity<byte[]> downloadPotteryCountStat(@RequestParam("relicCode") String relicCode,
                                                           @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicPotteryCountService.exportStatDocx(relicCode, layerName, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        String dlName = resolveStatDownloadName(relicCode, RelicAttachmentTypeEnum.POTTERY_COUNT.getCode(), relicCode + layerSuffix(layerName) + "陶片数量统计表.docx");
        headers.setContentDispositionFormData("attachment", encodeFileName(dlName));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /* ==================== 器型统计表（遗迹级交叉统计矩阵，行=器形动态，列=陶质×陶色） ==================== */

    /** 查询某遗迹下的全部器型统计记录 */
    @GetMapping("/listPotteryType")
    public List<RelicPotteryTypeVO> listPotteryType(@RequestParam("relicCode") String relicCode) {
        return relicPotteryTypeService.listByRelicCode(relicCode);
    }

    /** 查询某遗迹某层位下的器型统计记录 */
    @GetMapping("/listPotteryTypeByLayer")
    public List<RelicPotteryTypeVO> listPotteryTypeByLayer(@RequestParam("relicCode") String relicCode,
                                                            @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return relicPotteryTypeService.listByRelicCodeAndLayer(relicCode, layerName);
    }

    /** 查询某遗迹的器形行清单（器型统计表的行集合与行序） */
    @GetMapping("/listPotteryTypePatternRows")
    public List<String> listPotteryTypePatternRows(@RequestParam("relicCode") String relicCode,
                                                   @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        return relicPotteryTypeService.listPatternRows(relicCode, layerName);
    }

    /** 查询某遗迹器型统计表已录入的全部层位（去重，升序） */
    @GetMapping("/listPotteryTypeLayers")
    public List<String> listPotteryTypeLayers(@RequestParam("relicCode") String relicCode) {
        return relicPotteryTypeService.listLayers(relicCode);
    }

    /** 手工删除一个器形行（同时清除该器形的统计数） */
    @PostMapping("/deletePotteryTypePatternRow")
    public String deletePotteryTypePatternRow(@RequestParam("relicCode") String relicCode,
                                               @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName,
                                               @RequestParam("patternName") String patternName) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicPotteryTypeService.deletePatternRow(relicCode, layerName, patternName);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 导入「器型统计表」Word 附件中的表格（合并单元格按 Excel 语义展开为 TSV），原件存档为 FILE_TYPE=6 */
    @PostMapping("/importPotteryTypeDocx")
    public String importPotteryTypeDocx(@RequestParam("relicCode") String relicCode,
                                         @RequestParam("file") MultipartFile file,
                                         @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        String tsv = relicPotteryTypeService.parseDocxTable(file);
        // 记录文档下方的统计人/填表时间/审核人，供下载统计表回填
        relicStatSignatureService.saveFromDocx(relicCode, RelicAttachmentTypeEnum.POTTERY_TYPE_STATISTICS.getCode(), layerName, file);
        relicInfoService.replaceAttachment(relicCode, RelicAttachmentTypeEnum.POTTERY_TYPE_STATISTICS.getCode(), file);
        return tsv;
    }

    /** 保存单格器型统计数据（dbId 为空走新增，非空走更新） */
    @PostMapping("/addPotteryType")
    public String addPotteryType(@RequestBody RelicPotteryTypeRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        relicPotteryTypeService.savePotteryType(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入器型统计数据（Word 导入场景，整批同事务） */
    @PostMapping("/addPotteryTypeBatch")
    public String addPotteryTypeBatch(@RequestBody RelicPotteryTypeRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        int n = relicPotteryTypeService.importPotteryTypeBatch(requestVO);
        return "成功导入 " + n + " 条数据";
    }

    /** 按主键删除单格器型统计数据 */
    @PostMapping("/deletePotteryType")
    public String deletePotteryType(@RequestParam("dbId") String dbId) {
        String relicCode = relicPotteryTypeService.getRelicCodeByDbId(dbId);
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicPotteryTypeService.deletePotteryType(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 下载「器型统计表」空白 Word 模板 */
    @GetMapping("/downloadPotteryTypeTemplate")
    public ResponseEntity<byte[]> downloadPotteryTypeTemplate(@RequestParam("relicCode") String relicCode) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicPotteryTypeService.exportTemplateDocx(relicCode, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(relicCode + "陶片器形统计表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 下载「器型统计表」数据 Word 文档（表格下方含统计人/填表时间/审核者） */
    @GetMapping("/downloadPotteryTypeStat")
    public ResponseEntity<byte[]> downloadPotteryTypeStat(@RequestParam("relicCode") String relicCode,
                                                          @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicPotteryTypeService.exportStatDocx(relicCode, layerName, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        String dlName = resolveStatDownloadName(relicCode, RelicAttachmentTypeEnum.POTTERY_TYPE_STATISTICS.getCode(), relicCode + layerSuffix(layerName) + "陶片器形统计表.docx");
        headers.setContentDispositionFormData("attachment", encodeFileName(dlName));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /* ==================== 出土器物登记表（遗迹级行式清单，网页分页20条/页） ==================== */

    /** 分页查询某遗迹的出土器物记录 */
    @GetMapping("/listArtifactPage")
    public Map<String, Object> listArtifactPage(@RequestParam("relicCode") String relicCode,
                                                 @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                                                 @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return relicArtifactService.listPage(relicCode, pageNum, pageSize);
    }

    /** 保存/更新一条出土器物记录 */
    @PostMapping("/addArtifact")
    public String addArtifact(@RequestBody RelicArtifactVO vo) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, vo.getRelicCode());
        relicArtifactService.save(vo);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入出土器物记录 */
    @PostMapping("/addArtifactBatch")
    public String addArtifactBatch(@RequestParam("relicCode") String relicCode,
                                    @RequestParam(value = "mode", defaultValue = "replace") String mode,
                                    @RequestBody List<RelicArtifactVO> items) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        int n = relicArtifactService.importBatch(relicCode, items, mode);
        return "成功导入 " + n + " 条数据";
    }

    /** 删除一条出土器物记录 */
    @PostMapping("/deleteArtifact")
    public String deleteArtifact(@RequestParam("dbId") String dbId) {
        String relicCode = relicArtifactService.getRelicCodeByDbId(dbId);
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicArtifactService.delete(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 导入「出土器物登记表」Word/doc 附件，解析为结构化记录，原件存档 FILE_TYPE=3 */
    @PostMapping("/importArtifactDoc")
    public Map<String, Object> importArtifactDoc(@RequestParam("relicCode") String relicCode,
                                                  @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        Map<String, Object> result = relicArtifactService.parseDocx(file);
        relicInfoService.replaceAttachment(relicCode, RelicAttachmentTypeEnum.ARTIFACT_REGISTER.getCode(), file);
        return result;
    }

    /** 下载「出土器物登记表」空白模板 */
    @GetMapping("/downloadArtifactTemplate")
    public ResponseEntity<byte[]> downloadArtifactTemplate(@RequestParam("relicCode") String relicCode) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicArtifactService.exportTemplateDocx(relicCode);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(relicCode + "出土器物登记表.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 下载「出土器物登记表」数据文档（按附件版式分页） */
    @GetMapping("/downloadArtifactStat")
    public ResponseEntity<byte[]> downloadArtifactStat(@RequestParam("relicCode") String relicCode,
                                                        @RequestParam(value = "location", required = false, defaultValue = "") String location,
                                                        @RequestParam(value = "excavator", required = false, defaultValue = "") String excavator,
                                                        @RequestParam(value = "excavDate", required = false, defaultValue = "") String excavDate) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicArtifactService.exportStatDocx(relicCode, location, excavator, excavDate);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        String dlName = resolveStatDownloadName(relicCode, RelicAttachmentTypeEnum.ARTIFACT_REGISTER.getCode(), relicCode + "出土器物登记表.docx");
        headers.setContentDispositionFormData("attachment", encodeFileName(dlName));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /* ==================== 兽骨鉴定表（遗迹级行式清单，122列+JSON，网页分页20条/页） ==================== */

    /** 分页查询某遗迹的兽骨鉴定记录 */
    @GetMapping("/listBonePage")
    public Map<String, Object> listBonePage(@RequestParam("relicCode") String relicCode,
                                             @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                                             @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return relicBoneAppraisalService.listPage(relicCode, pageNum, pageSize);
    }

    /** 获取兽骨鉴定表 122 列表头定义 */
    @GetMapping("/listBoneHeaders")
    public Map<String, Object> listBoneHeaders() {
        Map<String, Object> res = new java.util.HashMap<String, Object>();
        res.put("headers", relicBoneAppraisalService.headers());
        return res;
    }

    /** 保存/更新一条兽骨鉴定记录 */
    @PostMapping("/addBone")
    public String addBone(@RequestBody RelicBoneAppraisalVO vo) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, vo.getRelicCode());
        relicBoneAppraisalService.save(vo);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 单格编辑：更新 dataJson 中某列值 */
    @PostMapping("/updateBoneCell")
    public String updateBoneCell(@RequestParam("dbId") String dbId,
                                 @RequestParam("colKey") String colKey,
                                 @RequestParam(value = "colValue", defaultValue = "") String colValue) {
        String relicCode = relicBoneAppraisalService.getRelicCodeByDbId(dbId);
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicBoneAppraisalService.updateCell(dbId, colKey, colValue);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入兽骨鉴定记录 */
    @PostMapping("/addBoneBatch")
    public String addBoneBatch(@RequestParam("relicCode") String relicCode,
                               @RequestParam(value = "mode", defaultValue = "replace") String mode,
                               @RequestBody List<RelicBoneAppraisalVO> items) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        int n = relicBoneAppraisalService.importBatch(relicCode, items, mode);
        return "成功导入 " + n + " 条数据";
    }

    /** 删除一条兽骨鉴定记录 */
    @PostMapping("/deleteBone")
    public String deleteBone(@RequestParam("dbId") String dbId) {
        String relicCode = relicBoneAppraisalService.getRelicCodeByDbId(dbId);
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicBoneAppraisalService.delete(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 导入「兽骨鉴定表」xlsx 附件，解析为结构化记录，原件存档 FILE_TYPE=8 */
    @PostMapping("/importBoneExcel")
    public Map<String, Object> importBoneExcel(@RequestParam("relicCode") String relicCode,
                                               @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        Map<String, Object> result = relicBoneAppraisalService.parseExcel(file);
        relicInfoService.replaceAttachment(relicCode, RelicAttachmentTypeEnum.ANIMAL_BONE_APPRAISAL.getCode(), file);
        return result;
    }

    /** 下载「兽骨鉴定表」空白模板 xlsx */
    @GetMapping("/downloadBoneTemplate")
    public ResponseEntity<byte[]> downloadBoneTemplate(@RequestParam("relicCode") String relicCode) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicBoneAppraisalService.exportTemplateXlsx(relicCode);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(relicCode + "兽骨鉴定表.xlsx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 下载「兽骨鉴定表」数据文档 xlsx（按附件122列表头） */
    @GetMapping("/downloadBoneStat")
    public ResponseEntity<byte[]> downloadBoneStat(@RequestParam("relicCode") String relicCode) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicBoneAppraisalService.exportStatXlsx(relicCode);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        String dlName = resolveStatDownloadName(relicCode, RelicAttachmentTypeEnum.ANIMAL_BONE_APPRAISAL.getCode(), relicCode + "兽骨鉴定表.xlsx");
        headers.setContentDispositionFormData("attachment", encodeFileName(dlName));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /* ==================== 器物卡片（遗迹级行式清单，网页分页20条/页） ==================== */

    /** 分页查询某遗迹的器物卡片 */
    @GetMapping("/listCardPage")
    public Map<String, Object> listCardPage(@RequestParam("relicCode") String relicCode,
                                             @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                                             @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return relicArtifactCardService.listPage(relicCode, pageNum, pageSize);
    }

    /** 保存/更新一张器物卡片 */
    @PostMapping("/addCard")
    public String addCard(@RequestBody RelicArtifactCardVO vo) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, vo.getRelicCode());
        relicArtifactCardService.save(vo);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入器物卡片 */
    @PostMapping("/addCardBatch")
    public String addCardBatch(@RequestParam("relicCode") String relicCode,
                               @RequestParam(value = "mode", defaultValue = "replace") String mode,
                               @RequestBody List<RelicArtifactCardVO> items) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        int n = relicArtifactCardService.importBatch(relicCode, items, mode);
        return "成功导入 " + n + " 张卡片";
    }

    /** 删除一张器物卡片 */
    @PostMapping("/deleteCard")
    public String deleteCard(@RequestParam("dbId") String dbId) {
        String relicCode = relicArtifactCardService.getRelicCodeByDbId(dbId);
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicArtifactCardService.delete(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 导入「器物卡片」docx 附件，解析为结构化记录，原件存档 FILE_TYPE=7 */
    @PostMapping("/importCardDocx")
    public Map<String, Object> importCardDocx(@RequestParam("relicCode") String relicCode,
                                              @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        Map<String, Object> result = relicArtifactCardService.parseDocx(file);
        relicInfoService.replaceAttachment(relicCode, RelicAttachmentTypeEnum.ARTIFACT_CARD.getCode(), file);
        return result;
    }

    /** 下载「器物卡片」空白模板 */
    @GetMapping("/downloadCardTemplate")
    public ResponseEntity<byte[]> downloadCardTemplate(@RequestParam("relicCode") String relicCode) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicArtifactCardService.exportTemplateDocx(relicCode);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(relicCode + "器物卡片.docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 下载「器物卡片」数据文档（每页一张卡片） */
    @GetMapping("/downloadCardStat")
    public ResponseEntity<byte[]> downloadCardStat(@RequestParam("relicCode") String relicCode) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicArtifactCardService.exportStatDocx(relicCode);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        String dlName = resolveStatDownloadName(relicCode, RelicAttachmentTypeEnum.ARTIFACT_CARD.getCode(), relicCode + "器物卡片.docx");
        headers.setContentDispositionFormData("attachment", encodeFileName(dlName));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * 取当前登录用户姓名（用于文档抬头「统计人」）
     */
    private String currentUserName() {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        return user == null ? "" : user.getUserName();
    }

    /**
     * 根据遗迹附件主键下载文件
     * <p>根据附件主键查询附件记录并读取磁盘文件内容，以附件形式（Content-Disposition: attachment）
     * 返回文件流；响应文件名优先使用原始文件名（fileName），缺失时回退为存储文件名。</p>
     *
     * @param dbId 附件主键
     * @return 文件下载响应（含文件字节流与下载头）
     */
    @GetMapping("/downloadAttachment")
    public ResponseEntity<byte[]> downloadAttachment(@RequestParam("dbId") String dbId) {
        // 1. 查询附件记录，获取原始文件名（用于下载时展示）
        RelicAttachmentDO attachment = relicInfoService.getAttachmentById(dbId);
        String downloadName = attachment != null && attachment.getFileName() != null
                ? attachment.getFileName()
                : dbId;
        // 2. 读取文件字节内容（记录/文件缺失时返回 404，交由前端提示，避免异常被包成 JSON）
        byte[] bytes;
        try {
            bytes = relicInfoService.downloadAttachment(dbId);
        } catch (RuntimeException e) {
            return new ResponseEntity<>(org.springframework.http.HttpStatus.NOT_FOUND);
        }
        // 3. 组装下载响应头（文件名做 URL 编码，兼容中文名）
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodeFileName(downloadName));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * 根据遗迹附件主键在线预览文件
     * <p>与下载不同，本接口以 {@code Content-Disposition: inline} 返回，并按文件扩展名设置正确的
     * MIME 类型（图片 / 视频 / PDF），使浏览器能够直接渲染、无需先下载到本地。视频类文件支持
     * HTTP Range 请求，便于在浏览器中拖动进度条。</p>
     *
     * @param dbId        附件主键
     * @param rangeHeader 浏览器可能携带的 Range 请求头（用于视频分段加载）
     * @return 文件预览响应（内联展示）
     */
    @GetMapping("/previewAttachment")
    public ResponseEntity<byte[]> previewAttachment(@RequestParam("dbId") String dbId,
                                                   @RequestHeader(value = "Range", required = false) String rangeHeader) {
        // 1. 查询附件记录，获取原始文件名（用于推断 MIME 类型与预览标题）
        RelicAttachmentDO attachment = relicInfoService.getAttachmentById(dbId);
        if (attachment == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).body(null);
        }
        // 2. 读取文件字节内容（文件缺失时返回 404，避免异常暴露）
        byte[] bytes;
        try {
            bytes = relicInfoService.downloadAttachment(dbId);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).body(null);
        }
        String name = attachment.getFileName() != null && !attachment.getFileName().trim().isEmpty()
                ? attachment.getFileName()
                : (attachment.getFileUrl() != null ? attachment.getFileUrl() : dbId);
        MediaType mediaType = detectMediaType(name);

        // 3. 组装内联预览响应头（文件名做 URL 编码，兼容中文名）
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDispositionFormData("inline", encodeFileName(name));
        headers.set("Accept-Ranges", "bytes");
        long total = bytes.length;

        // 4. 处理 Range 请求（视频拖动进度条）：仅返回请求区间，状态码 206
        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            String range = rangeHeader.substring("bytes=".length()).split(",")[0].trim();
            long start = 0;
            long end = total - 1;
            try {
                if (range.contains("-")) {
                    String[] parts = range.split("-");
                    if (!parts[0].isEmpty()) {
                        start = Long.parseLong(parts[0]);
                    }
                    if (parts.length > 1 && !parts[1].isEmpty()) {
                        end = Long.parseLong(parts[1]);
                    }
                }
                if (end >= total) {
                    end = total - 1;
                }
                if (start < 0 || start > end || start >= total) {
                    headers.set("Content-Range", "bytes */" + total);
                    return new ResponseEntity<>(org.springframework.http.HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE);
                }
            } catch (NumberFormatException e) {
                start = 0;
                end = total - 1;
            }
            long len = end - start + 1;
            byte[] slice = Arrays.copyOfRange(bytes, (int) start, (int) end + 1);
            headers.setContentLength(len);
            headers.set("Content-Range", "bytes " + start + "-" + end + "/" + total);
            return new ResponseEntity<>(slice, headers, org.springframework.http.HttpStatus.PARTIAL_CONTENT);
        }

        headers.setContentLength(total);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * 根据文件名扩展名推断预览所需的 MIME 类型。
     * 仅识别图片、视频、PDF 等浏览器可直接渲染的类型，其余回退为 application/octet-stream。
     *
     * @param fileName 文件名（含扩展名）
     * @return 对应的 MediaType
     */
    private MediaType detectMediaType(String fileName) {
        if (fileName == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return MediaType.IMAGE_JPEG;
        }
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (lower.endsWith(".gif")) {
            return MediaType.IMAGE_GIF;
        }
        if (lower.endsWith(".webp")) {
            return MediaType.valueOf("image/webp");
        }
        if (lower.endsWith(".bmp")) {
            return MediaType.valueOf("image/bmp");
        }
        if (lower.endsWith(".mp4")) {
            return MediaType.valueOf("video/mp4");
        }
        if (lower.endsWith(".mov")) {
            return MediaType.valueOf("video/quicktime");
        }
        if (lower.endsWith(".webm")) {
            return MediaType.valueOf("video/webm");
        }
        if (lower.endsWith(".pdf")) {
            return MediaType.APPLICATION_PDF;
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    /**
     * 统计表/登记表等下载时的文件名：统一使用「遗迹编号 + 表名」。
     * <p>下载内容由数据库实时生成，故文件名以当前遗迹号命名，不沿用上传时的原始文件名，
     * 避免原始文件名携带其他遗迹标识造成误导。</p>
     *
     * @param relicCode    遗迹编号
     * @param fileType     附件类型编码（保留参数以兼容调用点）
     * @param defaultName  文件名（遗迹编号 + 固定表名）
     * @return 下载展示用文件名
     */
    /** 下载文件名层位后缀：空层位返回空串，否则返回 "-<层位>" */
    private String layerSuffix(String layerName) {
        return (layerName == null || layerName.trim().isEmpty()) ? "" : "-" + layerName.trim();
    }

    private String resolveStatDownloadName(String relicCode, Integer fileType, String defaultName) {
        return defaultName;
    }

    /**
     * 对下载文件名做 UTF-8 URL 编码，避免中文文件名在响应头中乱码。
     *
     * @param fileName 文件名
     * @return 编码后的文件名
     */
    private String encodeFileName(String fileName) {
        if (fileName == null) {
            return "attachment";
        }
        try {
            return URLEncoder.encode(fileName, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return fileName;
        }
    }

    /* ==================== 瓦片统计表 / 砖块统计表 ==================== */

    /** 查询瓦片/砖块统计数据 */
    @GetMapping("/listBrickTile")
    public List<RelicBrickTileVO> listBrickTile(@RequestParam("relicCode") String relicCode,
                                                @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName,
                                                @RequestParam("statType") Integer statType) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        return relicBrickTileService.listData(relicCode, layerName, statType);
    }

    /** 查询瓦片/砖块已录入层位 */
    @GetMapping("/listBrickTileLayers")
    public List<String> listBrickTileLayers(@RequestParam("relicCode") String relicCode,
                                            @RequestParam("statType") Integer statType) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        return relicBrickTileService.listLayers(relicCode, statType);
    }

    /** 查询瓦片/砖块行清单 */
    @GetMapping("/listBrickTileRows")
    public List<RelicBrickTileRequestVO.Row> listBrickTileRows(@RequestParam("relicCode") String relicCode,
                                                               @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName,
                                                               @RequestParam("statType") Integer statType) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        return relicBrickTileService.listRows(relicCode, layerName, statType);
    }

    /** 解析瓦片/砖块统计表 Word（只解析不落库） */
    @PostMapping("/importBrickTileDocx")
    public String importBrickTileDocx(@RequestParam("relicCode") String relicCode,
                                      @RequestParam("statType") Integer statType,
                                      @RequestParam("file") MultipartFile file) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        return relicBrickTileService.parseDocxTable(file, statType);
    }

    /** 保存单格 */
    @PostMapping("/addBrickTile")
    public String addBrickTile(@RequestBody RelicBrickTileRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        relicBrickTileService.saveCell(requestVO);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 批量导入（replace 整批） */
    @PostMapping("/addBrickTileBatch")
    public String addBrickTileBatch(@RequestBody RelicBrickTileRequestVO requestVO) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, requestVO.getRelicCode());
        int n = relicBrickTileService.importBatch(requestVO);
        return "成功导入 " + n + " 条数据";
    }

    /** 按主键删除单格 */
    @PostMapping("/deleteBrickTile")
    public String deleteBrickTile(@RequestParam("dbId") String dbId) {
        String relicCode = relicBrickTileService.getRelicCodeByDbId(dbId);
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicBrickTileService.deleteCell(dbId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 删除一行（数据+行清单） */
    @PostMapping("/deleteBrickTileRow")
    public String deleteBrickTileRow(@RequestParam("relicCode") String relicCode,
                                     @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName,
                                     @RequestParam("statType") Integer statType,
                                     @RequestParam("groupName") String groupName,
                                     @RequestParam("rowName") String rowName) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicBrickTileService.deleteRow(relicCode, layerName, statType, groupName, rowName);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 新增一行清单 */
    @PostMapping("/addBrickTileRow")
    public String addBrickTileRow(@RequestParam("relicCode") String relicCode,
                                  @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName,
                                  @RequestParam("statType") Integer statType,
                                  @RequestParam(value = "groupName", required = false, defaultValue = "") String groupName,
                                  @RequestParam("rowName") String rowName) {
        dataPermissionService.assertCanEditRelicByRelicCode(session, relicCode);
        relicBrickTileService.addRow(relicCode, layerName, statType, groupName, rowName);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 下载瓦片/砖块统计表 Word */
    @GetMapping("/downloadBrickTileStat")
    public ResponseEntity<byte[]> downloadBrickTileStat(@RequestParam("relicCode") String relicCode,
                                                        @RequestParam(value = "layerName", required = false, defaultValue = "") String layerName,
                                                        @RequestParam("statType") Integer statType) {
        dataPermissionService.assertCanViewRelic(session, relicCode);
        byte[] bytes = relicBrickTileService.exportStatDocx(relicCode, layerName, statType, currentUserName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        String tableName = (statType != null && statType == 1) ? "瓦片统计表" : "砖块统计表";
        headers.setContentDispositionFormData("attachment", encodeFileName(relicCode + layerSuffix(layerName) + tableName + ".docx"));
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }
}
