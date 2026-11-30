package com.arch.nancheng.service;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.message.MessageDO;

/**
 * 消息服务接口（消息中心）
 */
public interface MessageService {

    PageResult<MessageDO> listByReceiver(String receiverCode, long pageNum, long pageSize, Integer readFlag);

    /**
     * 统计指定接收人的未读消息数（可按消息类型过滤）。
     *
     * @param receiverCode 接收人编码
     * @param type         消息类型过滤（TODO/APPROVE/REJECT/SYSTEM；null 表示全部类型）
     * @return 未读数
     */
    long countUnread(String receiverCode, String type);

    void markRead(String id, String receiverCode);

    /**
     * 标记指定接收人某业务（BIZ_ID）下的待办类（TYPE=TODO）消息为已读。
     * <p>用于“打开待审批事项”时，将对应业务的待办未读消息清除，使侧边栏未读徽标 -1。</p>
     *
     * @param bizId        业务主键（与消息 BIZ_ID 一致，如探方编号/遗迹或日记 DB_ID）
     * @param receiverCode 接收人编码
     */
    void markReadByBiz(String bizId, String receiverCode);

    void markAllRead(String receiverCode);
}
