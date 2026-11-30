package com.tva.startrail.controller;

import com.tva.startrail.common.BizException;
import com.tva.startrail.common.GlobalExceptionHandler;
import com.tva.startrail.service.TimelineService;
import com.tva.startrail.vo.NodeVO;
import com.tva.startrail.vo.TimelineEventVO;
import com.tva.startrail.vo.TimelineTrackVO;
import com.tva.startrail.vo.TimelineVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TimelineController MockMvc 契约测试（技术文档 V1.7 §5.5.8）
 */
@DisplayName("时间线聚合控制器测试")
@ExtendWith(MockitoExtension.class)
class TimelineControllerTest {

    @Mock
    TimelineService timelineService;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TimelineController(timelineService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("聚合查询——四条主线、ID 字符串、计数 number、时间格式")
    void getTimeline_Success() throws Exception {
        NodeVO node = new NodeVO();
        node.setId(200L);
        node.setEventId(100L);
        node.setHappenTime(LocalDateTime.of(2020, 1, 2, 0, 0));
        node.setContent("节点内容");

        TimelineEventVO event = new TimelineEventVO();
        event.setId(100L);
        event.setName("生活事件");
        event.setType(10);
        event.setStartTime(LocalDateTime.of(2020, 1, 1, 0, 0));
        event.setEndTime(LocalDateTime.of(2020, 1, 2, 0, 0));
        event.setNodes(List.of(node));

        TimelineTrackVO life = new TimelineTrackVO();
        life.setType(10);
        life.setEventCount(1);
        life.setNodeCount(1);
        life.setEvents(List.of(event));

        List<TimelineTrackVO> tracks = List.of(
                life,
                emptyTrack(20),
                emptyTrack(30),
                emptyTrack(40)
        );

        TimelineVO vo = new TimelineVO();
        vo.setGeneratedAt(LocalDateTime.of(2026, 11, 30, 12, 0));
        vo.setRange(range(LocalDateTime.of(2020, 1, 1, 0, 0), LocalDateTime.of(2020, 1, 2, 0, 0)));
        TimelineVO.Stats stats = new TimelineVO.Stats();
        stats.setEventCount(1);
        stats.setNodeCount(1);
        vo.setStats(stats);
        vo.setTracks(tracks);
        when(timelineService.getTimeline()).thenReturn(vo);

        mockMvc.perform(get("/api/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.generatedAt").value("2026-11-30 12:00:00"))
                .andExpect(jsonPath("$.data.range.from").value("2020-01-01 00:00:00"))
                .andExpect(jsonPath("$.data.stats.eventCount").isNumber())
                .andExpect(jsonPath("$.data.stats.nodeCount").isNumber())
                .andExpect(jsonPath("$.data.tracks.length()").value(4))
                .andExpect(jsonPath("$.data.tracks[0].type").value(10))
                .andExpect(jsonPath("$.data.tracks[0].eventCount").isNumber())
                .andExpect(jsonPath("$.data.tracks[0].nodeCount").isNumber())
                .andExpect(jsonPath("$.data.tracks[1].type").value(20))
                .andExpect(jsonPath("$.data.tracks[1].events.length()").value(0))
                .andExpect(jsonPath("$.data.tracks[0].events[0].id").isString())
                .andExpect(jsonPath("$.data.tracks[0].events[0].id").value("100"))
                .andExpect(jsonPath("$.data.tracks[0].events[0].nodes[0].id").isString())
                .andExpect(jsonPath("$.data.tracks[0].events[0].nodes[0].id").value("200"))
                .andExpect(jsonPath("$.data.tracks[0].events[0].nodes[0].eventId").isString())
                .andExpect(jsonPath("$.data.tracks[0].events[0].nodes[0].eventId").value("100"));
    }

    @Test
    @DisplayName("未登录——业务层 401 透出")
    void getTimeline_Unauthorized() throws Exception {
        when(timelineService.getTimeline())
                .thenThrow(new BizException(401, "未登录或 Token 已失效"));

        mockMvc.perform(get("/api/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.msg").value("未登录或 Token 已失效"));
    }

    private TimelineTrackVO emptyTrack(int type) {
        TimelineTrackVO track = new TimelineTrackVO();
        track.setType(type);
        track.setEventCount(0);
        track.setNodeCount(0);
        track.setEvents(List.of());
        return track;
    }

    private TimelineVO.Range range(LocalDateTime from, LocalDateTime to) {
        TimelineVO.Range range = new TimelineVO.Range();
        range.setFrom(from);
        range.setTo(to);
        return range;
    }
}
