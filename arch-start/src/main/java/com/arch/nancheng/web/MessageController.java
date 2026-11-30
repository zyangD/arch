package com.arch.nancheng.web;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.common.response.Result;
import com.arch.nancheng.domain.message.MessageDO;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.service.MessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;

/**
 * 消息中心控制器
 * <p>提供消息列表、未读计数、标记已读、全部已读接口；接收人取自当前登录会话。</p>
 */
@RestController
@RequestMapping("/message")
public class MessageController {

    @Autowired
    private MessageService messageService;

    private UserInfoDO currentUser(HttpSession session) {
        return (UserInfoDO) session.getAttribute("user");
    }

    @GetMapping("/list")
    public PageResult<MessageDO> list(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                     @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                     @RequestParam(value = "readFlag", required = false) Integer readFlag,
                                     HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return PageResult.build(pageNum, pageSize, 0, java.util.Collections.emptyList());
        }
        return messageService.listByReceiver(user.getUserCode(), pageNum, pageSize, readFlag);
    }

    @GetMapping("/unreadCount")
    public Result<Long> unreadCount(@RequestParam(value = "type", required = false) String type, HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.success(0L);
        }
        return Result.success(messageService.countUnread(user.getUserCode(), type));
    }

    @PostMapping("/markRead")
    public Result<Void> markRead(@RequestParam("id") String id, HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.failed("请先登录");
        }
        messageService.markRead(id, user.getUserCode());
        return Result.success(null);
    }

    @PostMapping("/markReadByBiz")
    public Result<Void> markReadByBiz(@RequestParam("bizId") String bizId, HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.failed("请先登录");
        }
        messageService.markReadByBiz(bizId, user.getUserCode());
        return Result.success(null);
    }

    @PostMapping("/markAllRead")
    public Result<Void> markAllRead(HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.failed("请先登录");
        }
        messageService.markAllRead(user.getUserCode());
        return Result.success(null);
    }
}
