package com.tva.startrail.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tva.startrail.common.UserContext;
import com.tva.startrail.entity.EventsInfo;
import com.tva.startrail.entity.TimelineNode;
import com.tva.startrail.mapper.EventsInfoMapper;
import com.tva.startrail.mapper.TimelineNodeMapper;
import com.tva.startrail.service.TimelineService;
import com.tva.startrail.vo.NodeVO;
import com.tva.startrail.vo.TimelineEventVO;
import com.tva.startrail.vo.TimelineTrackVO;
import com.tva.startrail.vo.TimelineVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * F3 星轨长卷聚合查询实现（技术文档 V1.7 §5.5）。
 *
 * <p>固定“两次查询 + 内存组装”：
 * <ol>
 *     <li>按当前用户查询全部事件；</li>
 *     <li>按事件 ID 分片查询节点，并按 eventId 分组；</li>
 *     <li>纯内存组装四主线、排序、首尾时间与统计。</li>
 * </ol>
 *
 * <p>后端只返回原始节点，不返回颜色、坐标、曲线控制点或 AI 拟合结果。
 */
@Service
@RequiredArgsConstructor
public class TimelineServiceImpl implements TimelineService {

    private static final List<Integer> TRACK_ORDER = List.of(10, 20, 30, 40);
    private static final int ID_CHUNK = 500;

    private static final Comparator<TimelineEventVO> EVENT_ORDER =
            Comparator.comparing(TimelineEventVO::getStartTime)
                    .thenComparing(TimelineEventVO::getId);

    private static final Comparator<TimelineNode> NODE_ORDER =
            Comparator.comparing(TimelineNode::getHappenTime)
                    .thenComparing(TimelineNode::getId);

    private final EventsInfoMapper eventsInfoMapper;
    private final TimelineNodeMapper timelineNodeMapper;

    @Override
    @Transactional(readOnly = true)
    public TimelineVO getTimeline() {
        Long userId = UserContext.require();

        // 1. 查事件
        List<EventsInfo> events = queryEvents(userId);
        if (events.isEmpty()) {
            return emptyTimeline();
        }

        // 2. 查节点（封装分片逻辑，结果按 eventId 分组）
        Map<Long, List<TimelineNode>> nodeMap = queryNodesGrouped(events);

        // 3. 组装（纯内存操作，无 DB）
        return assembleTimeline(events, nodeMap);
    }

    /**
     * 查询当前用户的全部事件，按主线、ID 稳定排序。
     */
    private List<EventsInfo> queryEvents(Long userId) {
        return eventsInfoMapper.selectList(
                new LambdaQueryWrapper<EventsInfo>()
                        .eq(EventsInfo::getUserId, userId)
                        .orderByAsc(EventsInfo::getType)
                        .orderByAsc(EventsInfo::getId));
    }

    /**
     * 按事件 ID 分片查询节点，并按 eventId 分组。
     */
    private Map<Long, List<TimelineNode>> queryNodesGrouped(List<EventsInfo> events) {
        List<Long> eventIds = events.stream()
                .map(EventsInfo::getId)
                .toList();

        List<TimelineNode> nodes = new ArrayList<>();
        for (int from = 0; from < eventIds.size(); from += ID_CHUNK) {
            int to = Math.min(from + ID_CHUNK, eventIds.size());
            nodes.addAll(queryNodes(eventIds.subList(from, to)));
        }

        return nodes.stream()
                .collect(Collectors.groupingBy(
                        TimelineNode::getEventId,
                        LinkedHashMap::new,
                        Collectors.toList()));
    }

    /**
     * 单次分片查询：按 eventId、发生时间、ID 排序。
     */
    private List<TimelineNode> queryNodes(List<Long> eventIds) {
        return timelineNodeMapper.selectList(
                new LambdaQueryWrapper<TimelineNode>()
                        .in(TimelineNode::getEventId, eventIds)
                        .orderByAsc(TimelineNode::getEventId)
                        .orderByAsc(TimelineNode::getHappenTime)
                        .orderByAsc(TimelineNode::getId));
    }

    /**
     * 纯内存组装：事件分桶 → 主线排序 → 统计与时间范围。
     */
    private TimelineVO assembleTimeline(List<EventsInfo> events,
                                        Map<Long, List<TimelineNode>> nodeMap) {
        Map<Integer, List<TimelineEventVO>> eventsByTrack = createTrackBuckets();

        for (EventsInfo event : events) {
            TimelineEventVO eventVO = toTimelineEvent(event, nodeMap.get(event.getId()));
            if (eventVO != null) {
                eventsByTrack.get(eventVO.getType()).add(eventVO);
            }
        }

        List<TimelineTrackVO> tracks = buildTracks(eventsByTrack);
        TimelineVO timeline = newTimeline();
        timeline.setTracks(tracks);
        fillStats(timeline, tracks);
        return timeline;
    }

    /**
     * 创建固定四条主线的空桶。
     */
    private Map<Integer, List<TimelineEventVO>> createTrackBuckets() {
        Map<Integer, List<TimelineEventVO>> buckets = new LinkedHashMap<>();
        for (Integer type : TRACK_ORDER) {
            buckets.put(type, new ArrayList<>());
        }
        return buckets;
    }

    /**
     * 将单个事件转换为出参；无节点事件或非四主线事件不参与长卷渲染。
     */
    private TimelineEventVO toTimelineEvent(EventsInfo event, List<TimelineNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return null;
        }
        if (!TRACK_ORDER.contains(event.getType())) {
            return null;
        }

        List<TimelineNode> sortedNodes = nodes.stream()
                .sorted(NODE_ORDER)
                .toList();

        TimelineEventVO eventVO = new TimelineEventVO();
        eventVO.setId(event.getId());
        eventVO.setName(event.getName());
        eventVO.setType(event.getType());
        eventVO.setStartTime(sortedNodes.get(0).getHappenTime());
        eventVO.setEndTime(sortedNodes.get(sortedNodes.size() - 1).getHappenTime());
        eventVO.setNodes(sortedNodes.stream().map(this::toNodeVO).toList());
        return eventVO;
    }

    /**
     * 重建四条主线，并在主线内按事件起点排序。
     */
    private List<TimelineTrackVO> buildTracks(Map<Integer, List<TimelineEventVO>> eventsByTrack) {
        List<TimelineTrackVO> tracks = new ArrayList<>(TRACK_ORDER.size());
        for (Integer type : TRACK_ORDER) {
            List<TimelineEventVO> trackEvents = eventsByTrack.get(type);
            trackEvents.sort(EVENT_ORDER);

            TimelineTrackVO track = new TimelineTrackVO();
            track.setType(type);
            track.setEventCount(trackEvents.size());
            track.setNodeCount(trackEvents.stream()
                    .mapToLong(event -> event.getNodes().size())
                    .sum());
            track.setEvents(trackEvents);
            tracks.add(track);
        }
        return tracks;
    }

    /**
     * 填充全局事件数、节点数以及全部节点的最早/最晚时间。
     */
    private void fillStats(TimelineVO timeline, List<TimelineTrackVO> tracks) {
        long eventCount = 0;
        long nodeCount = 0;
        LocalDateTime from = null;
        LocalDateTime to = null;

        for (TimelineTrackVO track : tracks) {
            eventCount += track.getEventCount();
            nodeCount += track.getNodeCount();

            for (TimelineEventVO event : track.getEvents()) {
                for (NodeVO node : event.getNodes()) {
                    LocalDateTime happenTime = node.getHappenTime();
                    if (from == null || happenTime.isBefore(from)) {
                        from = happenTime;
                    }
                    if (to == null || happenTime.isAfter(to)) {
                        to = happenTime;
                    }
                }
            }
        }

        timeline.getStats().setEventCount(eventCount);
        timeline.getStats().setNodeCount(nodeCount);
        timeline.getRange().setFrom(from);
        timeline.getRange().setTo(to);
    }

    /**
     * 空结果：仍返回固定四条空主线，range 为 null，stats 为 0。
     */
    private TimelineVO emptyTimeline() {
        TimelineVO timeline = newTimeline();
        timeline.setTracks(TRACK_ORDER.stream()
                .map(this::emptyTrack)
                .toList());
        return timeline;
    }

    /**
     * 统一的响应外壳，避免各处重复初始化 range / stats。
     */
    private TimelineVO newTimeline() {
        TimelineVO timeline = new TimelineVO();
        timeline.setGeneratedAt(LocalDateTime.now());
        timeline.setRange(new TimelineVO.Range());
        timeline.setStats(new TimelineVO.Stats());
        return timeline;
    }

    private TimelineTrackVO emptyTrack(Integer type) {
        TimelineTrackVO track = new TimelineTrackVO();
        track.setType(type);
        track.setEvents(List.of());
        return track;
    }

    private NodeVO toNodeVO(TimelineNode node) {
        NodeVO nodeVO = new NodeVO();
        nodeVO.setId(node.getId());
        nodeVO.setEventId(node.getEventId());
        nodeVO.setHappenTime(node.getHappenTime());
        nodeVO.setContent(node.getContent());
        return nodeVO;
    }
}
