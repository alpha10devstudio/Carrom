package com.carrom.aimhelper.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TrajectoryResult {
    private final List<TrajectorySegment> segments = new ArrayList<>();

    public void addSegment(TrajectorySegment segment) {
        segments.add(segment);
    }

    public List<TrajectorySegment> getSegments() {
        return Collections.unmodifiableList(segments);
    }
}
