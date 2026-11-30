package com.tva.startrail.controller;

import com.tva.startrail.common.Result;
import com.tva.startrail.service.TimelineService;
import com.tva.startrail.vo.TimelineVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * F3 星轨长卷聚合查询（技术文档 V1.7 §5.5）
 */
@Tag(name = "时间线聚合")
@RestController
@RequestMapping("/api/timeline")
@RequiredArgsConstructor
public class TimelineController {

    private final TimelineService timelineService;

    @Operation(summary = "F3 星轨长卷聚合查询（四主线 + 事件 + 有序节点）")
    @GetMapping
    public Result<TimelineVO> getTimeline() {
        return Result.ok(timelineService.getTimeline());
    }
}
