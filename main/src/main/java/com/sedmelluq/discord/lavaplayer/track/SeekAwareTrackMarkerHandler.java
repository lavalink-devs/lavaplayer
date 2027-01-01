package com.sedmelluq.discord.lavaplayer.track;

/**
 * A track marker handler which is notified when the playback position is changed by seeking.
 */
public interface SeekAwareTrackMarkerHandler extends TrackMarkerHandler {
    /**
     * Called when a seek moves the playback position. The marker is still active; {@link #handle(MarkerState)} is only
     * invoked once the marked position is reached, bypassed, or the marker is removed.
     *
     * @param position The playback position after the seek, in milliseconds
     */
    void handleSeek(long position);
}