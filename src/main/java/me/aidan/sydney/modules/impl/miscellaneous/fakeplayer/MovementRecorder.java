package me.aidan.sydney.modules.impl.miscellaneous.fakeplayer;

import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public class MovementRecorder {
    public enum State { IDLE, RECORDING, PLAYING }

    private final List<MovementFrame> frames = new ArrayList<>();
    private State state = State.IDLE;

    private int playbackIndex = 0;
    private MovementFrame lastPlayed = null;

    public void record(PlayerEntity player) {
        if (state != State.RECORDING) return;
        frames.add(new MovementFrame(player));
    }

    public void startRecording() {
        frames.clear();
        playbackIndex = 0;
        lastPlayed = null;
        state = State.RECORDING;
    }

    public int stopRecording() {
        state = State.IDLE;
        return frames.size();
    }

    public void startPlayback(GhostPlayer player) {
        MovementFrame start = frames.get(0);

        playbackIndex = 0;
        lastPlayed = null;

        player.refreshPositionAndAngles(start.x(), start.y(), start.z(), start.yaw(), start.pitch());
        player.setVelocity(Vec3d.ZERO);
        player.setMovement(0.0f);

        state = State.PLAYING;
    }

    public void stopPlayback() {
        state = State.IDLE;
    }

    public void tick(GhostPlayer player) {
        if (state != State.PLAYING) return;

        if (frames.isEmpty()) {
            state = State.IDLE;
            return;
        }

        if (playbackIndex >= frames.size()) {
            playbackIndex = 0;

            MovementFrame start = frames.get(0);
            player.refreshPositionAndAngles(start.x(), start.y(), start.z(), start.yaw(), start.pitch());
        }

        MovementFrame frame = frames.get(playbackIndex++);

        float movement = 0.0f;
        if (lastPlayed != null) {
            double deltaX = frame.x() - lastPlayed.x();
            double deltaZ = frame.z() - lastPlayed.z();
            movement = (float) Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
        }
        lastPlayed = frame;

        player.setMovement(movement);
        player.setYaw(frame.yaw());
        player.setPitch(frame.pitch());
        player.setHeadYaw(frame.head());
        player.setBodyYaw(frame.body());
        player.setPose(frame.pose());
        player.setSwimming(frame.pose() == EntityPose.SWIMMING);

        player.updateTrackedPositionAndAngles(frame.x(), frame.y(), frame.z(), frame.yaw(), frame.pitch(), 1);
        player.setVelocity(frame.velocity());
    }

    public void reset() {
        state = State.IDLE;
        playbackIndex = 0;
        lastPlayed = null;
    }

    public State getState() {
        return state;
    }

    public boolean isRecording() {
        return state == State.RECORDING;
    }

    public boolean isPlaying() {
        return state == State.PLAYING;
    }

    public boolean isEmpty() {
        return frames.isEmpty();
    }

    public int size() {
        return frames.size();
    }
}
