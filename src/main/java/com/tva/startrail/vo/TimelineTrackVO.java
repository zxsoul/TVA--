package com.tva.startrail.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * F3 星轨长卷中的一条主线（技术文档 V1.7 §5.5.2）
 *
 * 固定四条：10生活 / 20学业 / 30事业 / 40情感；空主线也返回。
 */
@Data
@Schema(description = "星轨长卷主线")
public class TimelineTrackVO {

    @Schema(description = "主线：10生活/20学业/30事业/40情感")
    private Integer type;

    @Schema(description = "该主线可渲染事件数（无节点事件不计）")
    private long eventCount;

    @Schema(description = "该主线节点总数")
    private long nodeCount;

    @Schema(description = "事件列表，按 startTime ASC, id ASC 排序")
    private List<TimelineEventVO> events;
}
