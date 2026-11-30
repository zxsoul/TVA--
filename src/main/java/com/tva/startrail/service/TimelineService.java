package com.tva.startrail.service;

import com.tva.startrail.vo.TimelineVO;

/**
 * F3 星轨长卷聚合查询（技术文档 V1.7 §5.5）
 */
public interface TimelineService {

    /**
     * 返回当前登录用户四主线的全部可渲染事件与有序节点。
     */
    TimelineVO getTimeline();
}
