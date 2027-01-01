package com.sedmelluq.discord.lavaplayer.track;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.sedmelluq.discord.lavaplayer.track.TrackMarkerHandler.MarkerState.BYPASSED;
import static com.sedmelluq.discord.lavaplayer.track.TrackMarkerHandler.MarkerState.REACHED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrackMarkerTrackerTest {
    @Test
    void forwardSeekBypassesMarkersBeforeSeekPosition() {
        RecordingMarkerHandler handler = new RecordingMarkerHandler();
        TrackMarkerTracker tracker = new TrackMarkerTracker();
        tracker.add(new TrackMarker(5000, handler), 0);

        tracker.checkSeekTimecode(10000);

        assertEquals(List.of(BYPASSED), handler.states);
    }

    @Test
    void backwardSeekNotifiesSeekAwareHandler() {
        RecordingSeekAwareHandler handler = new RecordingSeekAwareHandler();
        TrackMarkerTracker tracker = new TrackMarkerTracker();
        tracker.add(new TrackMarker(15_000, handler), 0);
        tracker.checkPlaybackTimecode(10_000);

        tracker.checkSeekTimecode(2000);

        assertTrue(handler.seekPositions.contains(2000L));
        assertEquals(List.of(), handler.states);
    }

    @Test
    void backwardSeekDoesNotNotifyRegularHandler() {
        RecordingMarkerHandler handler = new RecordingMarkerHandler();
        TrackMarkerTracker tracker = new TrackMarkerTracker();
        tracker.add(new TrackMarker(15_000, handler), 0);
        tracker.checkPlaybackTimecode(10_000);

        tracker.checkSeekTimecode(2000);

        assertEquals(List.of(), handler.states);
    }

    @Test
    void playbackStillReachesMarkerAfterBackwardSeek() {
        RecordingMarkerHandler handler = new RecordingMarkerHandler();
        TrackMarkerTracker tracker = new TrackMarkerTracker();
        tracker.add(new TrackMarker(15_000, handler), 0);
        tracker.checkPlaybackTimecode(10_000);

        tracker.checkSeekTimecode(2000);
        tracker.checkPlaybackTimecode(15_000);

        assertEquals(List.of(REACHED), handler.states);
    }

    private static class RecordingMarkerHandler implements TrackMarkerHandler {
        final List<MarkerState> states = new ArrayList<>();

        @Override
        public void handle(MarkerState state) {
            states.add(state);
        }
    }

    private static class RecordingSeekAwareHandler extends RecordingMarkerHandler implements SeekAwareTrackMarkerHandler {
        private final List<Long> seekPositions = new ArrayList<>();

        @Override
        public void handleSeek(long position) {
            seekPositions.add(position);
        }
    }
}