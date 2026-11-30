package com.arch.nancheng.common.response;

import lombok.Getter;

import java.io.Serializable;
import java.util.List;

@Getter
public class PageResult<T> implements Serializable {
    private String code;
    /**
     * 当前页码
     */
    private long pageNum;
    /**
     * 每页数量
     */
    private long pageSize;
    /**
     * 总记录数
     */
    private long total;
    /**
     * 总页数
     */
    private long totalPage;
    /**
     * 当前页数据
     */
    private List<T> list;

    private PageResult() {
    }

    /**
     * 构建分页结果对象
     *
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @param total    总记录数
     * @param list     当前页数据
     * @return 分页结果对象
     */
    public static <T> PageResult<T> build(long pageNum, long pageSize, long total, List<T> list) {
        return build(null, pageNum, pageSize, total, list);
    }

    public static <T> PageResult<T> build(String code, long pageNum, long pageSize, long total, List<T> list) {
        PageResult<T> result = new PageResult<>();
        result.code = code;
        result.pageNum = pageNum;
        result.pageSize = pageSize;
        result.total = total;
        result.totalPage = (long) Math.ceil((double) total / pageSize);
        result.list = list;
        return result;
    }
}
