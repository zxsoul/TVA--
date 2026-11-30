package com.tva.startrail.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tva.startrail.common.UserContext;
import com.tva.startrail.entity.EventsInfo;
import com.tva.startrail.entity.TimelineNode;
import com.tva.startrail.mapper.EventsInfoMapper;
import com.tva.startrail.mapper.TimelineNodeMapper;
import com.tva.startrail.vo.TimelineEventVO;
import com.tva.startrail.vo.TimelineTrackVO;
import com.tva.startrail.vo.TimelineVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.apache.ibatis.builder.MapperBuilderAssistant;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TimelineServiceImpl 单元测试（技术文档 V1.7 §5.5.8）
 */
@DisplayName("时间线聚合业务单元测试")
@ExtendWith(MockitoExtension.class)
class TimelineServiceImplTest {

    private static final Long USER_ID = 1L;

    @Mock
    EventsInfoMapper eventsInfoMapper;
    @Mock
    TimelineNodeMapper timelineNodeMapper;
    @InjectMocks
    TimelineServiceImpl timelineService;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, EventsInfo.class);
    }

    @BeforeEach
    void setUp() {
        UserContext.set(USER_ID);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private EventsInfo event(Long id, Integer type, String name) {
        EventsInfo e = new EventsInfo();
        e.setId(id);
        e.setUserId(USER_ID);
        e.setType(type);
        e.setName(name);
        return e;
    }

    private TimelineNode node(Long id, Long eventId, String happenTime, String content) {
        TimelineNode n = new TimelineNode();
        n.setId(id);
        n.setEventId(eventId);
        n.setHappenTime(LocalDateTime.parse(happenTime.replace(' ', 'T')));
        n.setContent(content);
        return n;
    }

    private TimelineTrackVO track(TimelineVO vo, int type) {
        return vo.getTracks().stream().filter(t -> t.getType() == type).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("空数据——固定四条空主线，range 为 null，stats 为 0")
    void emptyTimeline() {
        when(eventsInfoMapper.selectList(any())).thenReturn(List.of());

        TimelineVO vo = timelineService.getTimeline();

        assertEquals(4, vo.getTracks().size());
        assertEquals(List.of(10, 20, 30, 40),
                vo.getTracks().stream().map(TimelineTrackVO::getType).toList());
        assertTrue(vo.getTracks().stream().allMatch(t -> t.getEventCount() == 0 && t.getNodeCount() == 0));
        assertTrue(vo.getTracks().stream().allMatch(t -> t.getEvents().isEmpty()));
        assertNull(vo.getRange().getFrom());
        assertNull(vo.getRange().getTo());
        assertEquals(0, vo.getStats().getEventCount());
        assertEquals(0, vo.getStats().getNodeCount());
        assertNotNull(vo.getGeneratedAt());
        verify(timelineNodeMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("四主线分桶、事件与节点排序、首尾时间、无节点事件跳过")
    void groupSortAndSkipEmptyEvent() {
        EventsInfo lifeA = event(100L, 10, "生活A");
        EventsInfo lifeC = event(103L, 10, "生活C");
        EventsInfo studyEmpty = event(102L, 20, "学业空事件");
        EventsInfo careerB = event(101L, 30, "事业B");
        EventsInfo emotionEmpty = event(104L, 40, "情感空事件");

        // 故意乱序，验证服务端防御性排序
        TimelineNode a2 = node(12L, 100L, "2020-01-02 00:00:00", "第二节点");
        TimelineNode a1 = node(11L, 100L, "2020-01-01 00:00:00", "第一节点");
        TimelineNode c1 = node(13L, 103L, "2019-12-31 00:00:00", "单节点");
        TimelineNode b1 = node(14L, 101L, "2021-05-01 00:00:00", "事业节点");

        when(eventsInfoMapper.selectList(any()))
                .thenReturn(List.of(lifeA, lifeC, studyEmpty, careerB, emotionEmpty));
        when(timelineNodeMapper.selectList(any()))
                .thenReturn(List.of(a2, a1, c1, b1));

        TimelineVO vo = timelineService.getTimeline();

        assertEquals(4, vo.getTracks().size());
        TimelineTrackVO life = track(vo, 10);
        assertEquals(2, life.getEventCount());
        assertEquals(3, life.getNodeCount());
        assertEquals(List.of(103L, 100L),
                life.getEvents().stream().map(TimelineEventVO::getId).toList());
        TimelineEventVO eventA = life.getEvents().get(1);
        assertEquals(LocalDateTime.of(2020, 1, 1, 0, 0), eventA.getStartTime());
        assertEquals(LocalDateTime.of(2020, 1, 2, 0, 0), eventA.getEndTime());
        assertEquals(List.of(11L, 12L),
                eventA.getNodes().stream().map(n -> n.getId()).toList());

        TimelineTrackVO study = track(vo, 20);
        assertEquals(0, study.getEventCount());
        assertEquals(0, study.getNodeCount());
        assertTrue(study.getEvents().isEmpty());

        TimelineTrackVO career = track(vo, 30);
        assertEquals(1, career.getEventCount());
        assertEquals(1, career.getNodeCount());
        TimelineEventVO eventB = career.getEvents().get(0);
        assertEquals(eventB.getStartTime(), eventB.getEndTime());

        assertEquals(3, vo.getStats().getEventCount());
        assertEquals(4, vo.getStats().getNodeCount());
        assertEquals(LocalDateTime.of(2019, 12, 31, 0, 0), vo.getRange().getFrom());
        assertEquals(LocalDateTime.of(2021, 5, 1, 0, 0), vo.getRange().getTo());

        verify(eventsInfoMapper, times(1)).selectList(any());
        verify(timelineNodeMapper, times(1)).selectList(any());
    }

    @Test
    @DisplayName("同刻节点按 id 升序稳定排序")
    void sameHappenTimeSortById() {
        EventsInfo event = event(100L, 10, "同刻");
        TimelineNode n2 = node(20L, 100L, "2020-01-01 00:00:00", "后");
        TimelineNode n1 = node(10L, 100L, "2020-01-01 00:00:00", "前");
        when(eventsInfoMapper.selectList(any())).thenReturn(List.of(event));
        when(timelineNodeMapper.selectList(any())).thenReturn(List.of(n2, n1));

        TimelineVO vo = timelineService.getTimeline();

        TimelineEventVO e = track(vo, 10).getEvents().get(0);
        assertEquals(List.of(10L, 20L), e.getNodes().stream().map(n -> n.getId()).toList());
        assertEquals(e.getStartTime(), e.getEndTime());
    }

    @Test
    @DisplayName("事件超过 500 个时按 ID 分片查询，结果不重不漏")
    void chunkEventIds() {
        int total = 501;
        List<EventsInfo> events = LongStream.rangeClosed(1, total)
                .mapToObj(i -> event(i, 10, "E" + i))
                .toList();
        List<TimelineNode> firstChunk = LongStream.rangeClosed(1, 500)
                .mapToObj(i -> node(1000L + i, i, "2020-01-01 00:00:00", "N" + i))
                .toList();
        TimelineNode last = node(2000L, 501L, "2020-01-02 00:00:00", "N501");

        when(eventsInfoMapper.selectList(any())).thenReturn(events);
        when(timelineNodeMapper.selectList(any()))
                .thenReturn(firstChunk)
                .thenReturn(List.of(last));

        TimelineVO vo = timelineService.getTimeline();

        verify(timelineNodeMapper, times(2)).selectList(any());
        assertEquals(total, vo.getStats().getEventCount());
        assertEquals(total, vo.getStats().getNodeCount());
        assertEquals(total, track(vo, 10).getEventCount());
        assertEquals(total, track(vo, 10).getNodeCount());
    }

    @Test
    @DisplayName("查询只使用当前登录用户条件")
    void queryScopedToCurrentUser() {
        when(eventsInfoMapper.selectList(any())).thenReturn(List.of());
        timelineService.getTimeline();

        ArgumentCaptor<LambdaQueryWrapper<EventsInfo>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(eventsInfoMapper).selectList(captor.capture());
        LambdaQueryWrapper<EventsInfo> wrapper = captor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("user_id"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(USER_ID));
    }
}
