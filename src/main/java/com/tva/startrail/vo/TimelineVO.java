package com.tva.startrail.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * F3 星轨长卷聚合响应（技术文档 V1.7 §5.5）
 *
 * 一次返回当前用户四主线的全部可渲染事件与有序节点；不包含颜色、坐标或 AI 拟合结果。
 */
@Data
@Schema(description = "星轨长卷聚合数据")
public class TimelineVO {

    @Schema(description = "服务端生成时间，仅用于排查/日志")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime generatedAt;

    @Schema(description = "全部返回节点的最早/最晚发生时间；无节点时 from/to 为 null")
    private Range range;

    @Schema(description = "可渲染事件/节点总数")
    private Stats stats;

    @Schema(description = "固定 4 条主线，顺序为 10/20/30/40")
    private List<TimelineTrackVO> tracks;

    @Data
    @Schema(description = "时间范围")
    public static class Range {

        @Schema(description = "最早节点时间")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime from;

        @Schema(description = "最晚节点时间")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime to;
    }

    @Data
    @Schema(description = "统计")
    public static class Stats {

        @Schema(description = "可渲染事件总数（无节点事件不计）")
        private long eventCount;

        @Schema(description = "节点总数")
        private long nodeCount;
    }
}
