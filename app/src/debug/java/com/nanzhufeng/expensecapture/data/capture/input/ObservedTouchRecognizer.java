package com.nanzhufeng.expensecapture.data.capture.input;

import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/** Isolated feasibility probe only. No event consumption, injection, or production registration. */
public final class ObservedTouchRecognizer {
    private final int maxX, maxY;
    private final Map<Integer, Contact> active = new HashMap<>();
    private final List<Contact> gesture = new ArrayList<>();
    private int slot;
    private boolean rejected, dropped;
    private long started;

    public ObservedTouchRecognizer(int maxX, int maxY) {
        if (maxX <= 0 || maxY <= 0) throw new IllegalArgumentException("Invalid touch axes");
        this.maxX = maxX;
        this.maxY = maxY;
    }

    /** Protocol-B event; true only after a complete two-finger upward gesture is released. */
    public boolean accept(long timeMillis, int type, int code, int value) {
        // SYN_DROPPED requires device-state resynchronization. This bounded probe fails closed.
        if (type == 0 && code == 3) { dropped = true; active.clear(); gesture.clear(); }
        if (dropped) return false;
        if (type == 3) {
            if (code == 47) {
                slot = value;
                if (slot < 0 || slot > 31) rejected = true;
            } else if (code == 57) {
                if (value == -1) {
                    if (active.remove(slot) == null) rejected = true;
                } else {
                    if (gesture.isEmpty()) started = timeMillis;
                    if (active.containsKey(slot) || gesture.size() >= 2 || timeMillis - started > 300) {
                        rejected = true;
                    }
                    Contact contact = new Contact();
                    active.put(slot, contact);
                    gesture.add(contact);
                }
            } else if (code == 53 || code == 54) {
                Contact c = active.get(slot);
                if (c != null) {
                    if (code == 53) c.x = value;
                    else c.y = value;
                }
            }
        }
        if (type == 0 && code == 0) {
            for (Contact c : gesture) {
                if (c.x < 0 || c.y < 0 || c.x > maxX || c.y > maxY) { rejected = true; continue; }
                if (!c.hasStart) {
                    c.startX = c.x; c.startY = c.y; c.hasStart = true;
                    if (c.startY < maxY * .5) rejected = true;
                }
                double up = (c.startY - c.y) / (double) maxY;
                double horizontal = Math.abs(c.x - c.startX) / (double) maxX;
                if (up < -.025 || horizontal > .12) rejected = true;
                if (gesture.size() == 1 && active.size() == 1 && (up > .025 || horizontal > .025)) {
                    rejected = true;
                }
            }
            if (active.isEmpty()) {
                boolean trigger = !rejected && gesture.size() == 2 && timeMillis - started <= 1500;
                for (Contact c : gesture) {
                    double up = (c.startY - c.y) / (double) maxY;
                    double horizontal = Math.abs(c.x - c.startX) / (double) maxX;
                    trigger &= c.hasStart && up >= .08 && horizontal <= up * .75;
                }
                gesture.clear(); rejected = false;
                return trigger;
            }
        }
        return false;
    }

    private static final class Contact {
        int x = -1, y = -1, startX, startY;
        boolean hasStart;
    }

    public boolean isTrackingTwoFingers() { return !dropped && !rejected && gesture.size() == 2 && active.size() == 2; }
    public boolean hasActiveContacts() { return !active.isEmpty(); }
}
