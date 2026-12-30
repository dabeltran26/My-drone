package com.mydrone.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Numera lo que se ve y sigue al objetivo elegido por posición, tamaño y color. Ante la duda
 * lo da por perdido, y un objetivo perdido no se recupera solo.
 */
final class TargetTracker {
    static final long LOST_MS = 1000;
    private static final float MIN_COLOR = 0.5f;
    private static final float MAX_SIZE_CHANGE = 1.8f;
    /** Diferencia mínima entre los dos mejores candidatos para no dudar. */
    private static final float DOUBT_MARGIN = 0.15f;

    static final class Track {
        final int id;
        Detection detection;
        long seenAt;

        private Track(int id, Detection detection, long seenAt) {
            this.id = id;
            this.detection = detection;
            this.seenAt = seenAt;
        }
    }

    private final List<Track> tracks = new ArrayList<>();
    private Track selected;
    private boolean lost;
    private int nextId = 1;

    void update(List<Detection> detections, long now) {
        List<Detection> free = new ArrayList<>(detections);
        // El elegido escoge primero su detección.
        if (selected != null && !lost) {
            Detection best = null;
            float bestScore = 0;
            float secondScore = 0;
            for (Detection candidate : free) {
                float score = score(selected.detection, candidate);
                if (score > bestScore) {
                    secondScore = bestScore;
                    bestScore = score;
                    best = candidate;
                } else if (score > secondScore) {
                    secondScore = score;
                }
            }
            if (secondScore > 0 && bestScore - secondScore < DOUBT_MARGIN) {
                lost = true;
            } else if (best != null && now - selected.seenAt <= LOST_MS) {
                selected.detection = best;
                selected.seenAt = now;
                free.remove(best);
            } else if (now - selected.seenAt > LOST_MS) {
                lost = true;
            }
        }
        for (Track track : tracks) {
            if (track == selected) {
                continue;
            }
            Detection best = null;
            float bestScore = 0;
            for (Detection candidate : free) {
                float score = score(track.detection, candidate);
                if (score > bestScore) {
                    bestScore = score;
                    best = candidate;
                }
            }
            if (best != null) {
                track.detection = best;
                track.seenAt = now;
                free.remove(best);
            }
        }
        tracks.removeIf(track -> track != selected && now - track.seenAt > LOST_MS);
        for (Detection detection : free) {
            tracks.add(new Track(nextId++, detection, now));
        }
    }

    /** Mayor que 0 si la detección puede ser el mismo objetivo. */
    private static float score(Detection last, Detection candidate) {
        if (last.person != candidate.person) {
            return 0;
        }
        float reach = Math.max(0.1f, 1.5f * last.width());
        float distance = (float) Math.hypot(candidate.centerX() - last.centerX(),
                candidate.centerY() - last.centerY());
        float size = candidate.height() / last.height();
        float color = similarity(last.colors, candidate.colors);
        if (distance > reach || size > MAX_SIZE_CHANGE || size < 1 / MAX_SIZE_CHANGE || color < MIN_COLOR) {
            return 0;
        }
        return 0.6f * (1 - distance / reach) + 0.4f * color;
    }

    static float similarity(float[] a, float[] b) {
        float sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += Math.min(a[i], b[i]);
        }
        return sum;
    }

    void select(int id) {
        for (Track track : tracks) {
            if (track.id == id) {
                selected = track;
                lost = false;
                return;
            }
        }
    }

    void clear() {
        tracks.clear();
        selected = null;
        lost = false;
    }

    /** Lo que se ve ahora (visto en el último medio segundo). */
    List<Track> visible(long now) {
        List<Track> result = new ArrayList<>();
        for (Track track : tracks) {
            if (now - track.seenAt <= 500 && !(track == selected && lost)) {
                result.add(track);
            }
        }
        return result;
    }

    /** El objetivo elegido, o null si no hay ninguno o se perdió. */
    Track selected() {
        return lost ? null : selected;
    }

    boolean lost() {
        return lost;
    }
}
