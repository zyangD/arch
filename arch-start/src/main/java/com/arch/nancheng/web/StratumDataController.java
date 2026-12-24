package com.arch.nancheng.web;

import com.arch.nancheng.common.enums.ResultCodeEnum;
import com.arch.nancheng.service.DataPermissionService;
import com.arch.nancheng.service.StratumDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 地层编辑页数据接口（登记项/采集资料通用 CRUD 与附件）
 */
@RestController
@RequestMapping("/stratum/data")
public class StratumDataController {

    @Autowired
    private StratumDataService stratumDataService;

    @Autowired
    private DataPermissionService dataPermissionService;

    @Value("${stratum.attachment.upload-path:uploads/stratum-attachment}")
    private String uploadPath;

    @GetMapping("/list")
    public List<Map<String, Object>> list(@RequestParam(value = "module") String module,
                                          @RequestParam(value = "dbId") String dbId,
                                          @RequestParam(value = "regType", required = false) Integer regType,
                                          @RequestParam(value = "fileType", required = false) Integer fileType,
                                          HttpSession session) {
        dataPermissionService.assertCanViewStratumByDbId(session, dbId);
        return stratumDataService.list(module, dbId, regType, fileType);
    }

    @PostMapping("/save")
    public String save(@RequestParam(value = "module") String module,
                       @RequestParam(value = "dbId") String dbId,
                       @RequestBody Map<String, Object> body,
                       HttpSession session) {
        dataPermissionService.assertCanEditStratumByDbId(session, dbId);
        stratumDataService.save(module, dbId, body);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    @PostMapping("/delete")
    public String delete(@RequestParam(value = "module") String module,
                         @RequestParam(value = "dbId") String dbId,
                         @RequestParam(value = "recordId") String recordId,
                         HttpSession session) {
        dataPermissionService.assertCanEditStratumByDbId(session, dbId);
        stratumDataService.delete(module, dbId, recordId);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 采集资料附件上传（发掘记录/发掘记录表等） */
    @PostMapping("/upload")
    public String upload(@RequestParam(value = "dbId") String dbId,
                         @RequestParam(value = "fileType") Integer fileType,
                         @RequestParam(value = "file") MultipartFile file,
                         HttpSession session) throws IOException {
        dataPermissionService.assertCanEditStratumByDbId(session, dbId);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        Path dir = Paths.get(uploadPath);
        Files.createDirectories(dir);
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String stored = UUID.randomUUID().toString().replace("-", "") + "_" + original;
        Files.copy(file.getInputStream(), dir.resolve(stored));
        stratumDataService.saveAttachment(dbId, fileType, original, stored);
        return ResultCodeEnum.SUCCESS.getMessage();
    }

    /** 采集资料附件下载 */
    @GetMapping("/download")
    public ResponseEntity<byte[]> download(@RequestParam(value = "dbId") String dbId,
                                           @RequestParam(value = "recordId") String recordId,
                                           HttpSession session) throws IOException {
        dataPermissionService.assertCanViewStratumByDbId(session, dbId);
        Map<String, Object> att = stratumDataService.getAttachment(recordId);
        if (att == null) {
            throw new IllegalArgumentException("附件记录不存在");
        }
        String stored = String.valueOf(att.get("FILE_URL"));
        Path path = Paths.get(uploadPath).resolve(stored);
        if (!Files.exists(path)) {
            throw new IllegalArgumentException("附件文件不存在");
        }
        byte[] data = Files.readAllBytes(path);
        String name = String.valueOf(att.get("FILE_NAME"));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encode(name));
        return new ResponseEntity<byte[]>(data, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 登记项 Word 登记表下载 */
    @GetMapping("/downloadRegisterDoc")
    public ResponseEntity<byte[]> downloadRegisterDoc(@RequestParam(value = "module") String module,
                                                      @RequestParam(value = "dbId") String dbId,
                                                      @RequestParam(value = "regType", required = false) Integer regType,
                                                      @RequestParam(value = "statType", required = false) Integer statType,
                                                      @RequestParam(value = "title", required = false) String title,
                                                      HttpSession session) throws IOException {
        dataPermissionService.assertCanViewStratumByDbId(session, dbId);
        byte[] bytes = stratumDataService.buildRegisterDocx(module, dbId, regType, statType, title);
        String safeTitle = (title == null || title.trim().isEmpty()) ? "登记表" : title.trim();
        String fileName = "地层" + safeTitle + ".docx";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        headers.setContentDispositionFormData("attachment", encode(fileName));
        return new ResponseEntity<byte[]>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }

    private String encode(String name) throws IOException {
        return new String(name.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
    }
}
