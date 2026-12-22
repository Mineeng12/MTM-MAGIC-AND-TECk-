package com.magictech.util;

import com.magictech.MagicTechMod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Tiny "do this N ticks from now" scheduler. Runs on the server thread only. */
public final class Tasks {
    private static final class Task {
        final long runAt;
        final Runnable action;

        Task(long runAt, Runnable action) {
            this.runAt = runAt;
            this.action = action;
        }
    }

    private static final List<Task> QUEUE = new ArrayList<>();
    private static long now = 0;

    private Tasks() {}

    public static void later(int ticks, Runnable action) {
        QUEUE.add(new Task(now + Math.max(0, ticks), action));
    }

    /** Call once per server tick. */
    public static void tick() {
        now++;
        if (QUEUE.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        Iterator<Task> it = QUEUE.iterator();
        while (it.hasNext()) {
            Task t = it.next();
            if (t.runAt <= now) {
                due.add(t);
                it.remove();
            }
        }
        for (Task t : due) {
            try {
                t.action.run();
            } catch (Exception ex) {
                MagicTechMod.LOGGER.error("Scheduled effect failed", ex);
            }
        }
    }

    public static void clear() {
        QUEUE.clear();
    }
}
