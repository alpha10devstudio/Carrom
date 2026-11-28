package com.carrom.aimhelper.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TrajectoryResult {
    private final List<TrajectorySegment> segments = new ArrayList<>();
    private final boolean[] pocketHits = new boolean[4];

    public void addSegment(TrajectorySegment segment) {
        segments.add(segment);
    }

    public void markPocketHit(int pocketIndex) {
        if (pocketIndex >= 0 && pocketIndex < pocketHits.length) {
            pocketHits[pocketIndex] = true;
        }
    }

    public boolean isPocketHit(int pocketIndex) {
        return pocketIndex >= 0 && pocketIndex < pocketHits.length && pocketHits[pocketIndex];
    }

    public List<TrajectorySegment> getSegments() {
        return Collections.unmodifiableList(segments);
    }
}
