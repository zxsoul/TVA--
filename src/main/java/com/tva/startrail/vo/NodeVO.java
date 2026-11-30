package com.tva.startrail.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 时间节点响应（技术文档 §5.3）
 *
 * 接口契约：id/eventId 为 64 位雪花号，必须以 JSON 字符串传输。
 */
@Data
@Schema(description = "时间节点")
public class NodeVO {

    @Schema(type = "string", description = "节点 ID（64 位雪花号，字符串传输）", example = "2126287008167923714")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(type = "string", description = "所属事件 ID（64 位雪花号，字符串传输）", example = "2126287008167923714")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long eventId;

    @Schema(description = "发生时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime happenTime;

    @Schema(description = "节点内容")
    private String content;
}
