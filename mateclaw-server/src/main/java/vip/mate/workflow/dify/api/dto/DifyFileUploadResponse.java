package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：新增 Dify 工作流文件上传响应 DTO，向调试抽屉返回服务端绝对路径；代码来源：AI生成

import lombok.Data;

/** Dify 调试文件上传结果。path 为服务端落盘后的绝对路径，供下游节点读取。 */
@Data
public class DifyFileUploadResponse {

    /** 原始文件名。 */
    private String fileName;

    /** 服务端存储文件的绝对路径。 */
    private String path;

    /** 文件字节数。 */
    private Long size;

    /** 文件 MIME 类型。 */
    private String contentType;
}
