package com.arch.nancheng.domain.diary;

import lombok.Data;

import java.io.Serializable;

/**
 * 探方日记 ZIP 导出条目
 * <p>用于"探方日记列表"批量导出：每个条目对应压缩包内的一个 Word 文档，
 * {@code entryName} 为压缩包内相对路径（含文件名），{@code content} 为文档字节内容。</p>
 */
@Data
public class DiaryZipItem implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 压缩包内条目名（相对路径，含文件名），如 陈思远的发掘日记.doc */
    private String entryName;

    /** 文档字节内容（建议带 UTF-8 BOM 的 Word HTML） */
    private byte[] content;
}
