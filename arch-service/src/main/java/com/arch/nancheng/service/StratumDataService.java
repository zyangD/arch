package com.arch.nancheng.service;

import java.util.List;
import java.util.Map;

/**
 * 地层编辑页结构化数据服务（登记项/采集资料通用 CRUD）
 */
public interface StratumDataService {

    /** 查询某模块数据 */
    List<Map<String, Object>> list(String module, String stratumDbId, Integer regType, Integer fileType);

    /** 新增或更新一条记录（含 dbId 则更新，否则新增） */
    void save(String module, String stratumDbId, Map<String, Object> body);

    /** 逻辑删除一条记录 */
    void delete(String module, String stratumDbId, String dbId);

    /** 保存附件记录（文件由控制器落盘） */
    void saveAttachment(String stratumDbId, Integer fileType, String fileName, String storedName);

    /** 取附件记录 */
    Map<String, Object> getAttachment(String dbId);

    /** 生成登记项 Word 登记表 */
    byte[] buildRegisterDocx(String module, String stratumDbId, Integer regType, Integer statType, String title);
}
