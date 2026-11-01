package com.hoz.ds_quickemotes.client.anim;

public final class SlideTween {
    private float value;
    private float start;
    private float target;
    private float elapsed;
    private float duration;
    private boolean active;

    public void snap(final float newValue) {
        value = newValue;
        start = newValue;
        target = newValue;
        elapsed = 0f;
        active = false;
    }

    public void to(final float newTarget, final float durationMs) {
        if (active && newTarget == target) {
            return;
        }
        if (!active && value == newTarget) {
            target = newTarget;
            return;
        }
        start = value;
        target = newTarget;
        elapsed = 0f;
        duration = Math.max(1f, durationMs);
        active = true;
    }

    public void update(final float dtMs) {
        if (!active) {
            return;
        }
        elapsed += dtMs;
        if (elapsed >= duration) {
            value = target;
            active = false;
            return;
        }
        value = start + (target - start) * WheelAnim.easeOutCubic(elapsed / duration);
    }

    public float value() {
        return value;
    }

    public float target() {
        return target;
    }

    public boolean active() {
        return active;
    }
}
