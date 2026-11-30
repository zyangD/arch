package com.arch.nancheng.manager;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.message.MessageDO;

/**
 * 消息服务 Manager 接口（消息中心）
 */
public interface MessageManager {

    /**
     * 查询指定接收人的消息列表（按时间倒序分页）
     *
     * @param receiverCode 接收人编码
     * @param pageNum      页码（从 1 开始）
     * @param pageSize     每页数量
     * @param readFlag     已读状态过滤（0未读/1已读；null 表示全部）
     * @return 分页消息列表
     */
    PageResult<MessageDO> listByReceiver(String receiverCode, long pageNum, long pageSize, Integer readFlag);

    /**
     * 统计指定接收人的未读消息数（可按消息类型过滤）。
     *
     * @param receiverCode 接收人编码
     * @param type         消息类型过滤（TODO/APPROVE/REJECT/SYSTEM；null 表示全部类型）
     * @return 未读数
     */
    long countUnread(String receiverCode, String type);

    /**
     * 标记单条消息为已读（仅接收人本人可操作）
     *
     * @param id           消息主键
     * @param receiverCode 接收人编码
     */
    void markRead(String id, String receiverCode);

    /**
     * 标记指定接收人某业务（BIZ_ID）下的待办类（TYPE=TODO）消息为已读。
     *
     * @param bizId        业务主键
     * @param receiverCode 接收人编码
     */
    void markReadByBiz(String bizId, String receiverCode);

    /**
     * 标记接收人全部消息为已读
     *
     * @param receiverCode 接收人编码
     */
    void markAllRead(String receiverCode);
}
