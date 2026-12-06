package dev.taikin.mcplugins.cifviewer.model;

import java.util.List;

/** A sequence of crystal frames that share one atom count (MD/NEB trajectory). */
public final class CrystalTrajectory {

    private final String name;
    private final List<Crystal> frames;
    private final int atomsPerFrame;

    public CrystalTrajectory(String name, List<Crystal> frames) {
        if (frames == null || frames.isEmpty()) {
            throw new IllegalArgumentException("トラジェクトリにフレームがありません。");
        }
        this.name = name;
        this.frames = List.copyOf(frames);
        this.atomsPerFrame = frames.get(0).atoms().size();
        for (Crystal frame : this.frames) {
            if (frame.atoms().size() != atomsPerFrame) {
                throw new IllegalArgumentException(
                        "フレーム間で原子数が異なります（" + atomsPerFrame + " と "
                                + frame.atoms().size() + "）。");
            }
        }
    }

    public String name() {
        return name;
    }

    public List<Crystal> frames() {
        return frames;
    }

    public int frameCount() {
        return frames.size();
    }

    public int atomsPerFrame() {
        return atomsPerFrame;
    }

    public Crystal frame(int index) {
        return frames.get(Math.max(0, Math.min(frames.size() - 1, index)));
    }
}
