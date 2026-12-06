package dev.taikin.mcplugins.cifviewer.cif;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.taikin.mcplugins.cifviewer.model.Crystal;
import dev.taikin.mcplugins.cifviewer.model.CrystalTrajectory;
import org.junit.jupiter.api.Test;

class TrajectoryParserTest {

    private static final String EXTXYZ = """
            2
            Lattice="5.43 0.0 0.0 0.0 5.43 0.0 0.0 0.0 5.43" Properties=species:S:1:pos:R:3
            Si 0.0 0.0 0.0
            Si 1.3575 1.3575 1.3575
            2
            Lattice="5.43 0.0 0.0 0.0 5.43 0.0 0.0 0.0 5.43" Properties=species:S:1:pos:R:3
            Si 0.05 0.0 0.0
            Si 1.4075 1.3575 1.3575
            """;

    @Test
    void readsExtendedXyzFrames() {
        CrystalTrajectory trajectory = new TrajectoryParser().parse("md.extxyz", EXTXYZ);

        assertEquals(2, trajectory.frameCount());
        assertEquals(2, trajectory.atomsPerFrame());
        assertEquals(5.43, trajectory.frame(0).lattice().a(), 1.0e-6);
        assertEquals("Si", trajectory.frame(0).atoms().get(1).element());
        assertEquals(1.3575 / 5.43, trajectory.frame(0).atoms().get(1).x(), 1.0e-6);
        assertEquals(0.05 / 5.43, trajectory.frame(1).atoms().get(0).x(), 1.0e-6);
    }

    @Test
    void plainXyzUsesBoundingBoxAndKeepsFrames() {
        String text = """
                2
                frame 1
                C 0.0 0.0 0.0
                O 1.2 0.0 0.0
                2
                frame 2
                C 0.1 0.0 0.0
                O 1.3 0.0 0.0
                """;

        CrystalTrajectory trajectory = new TrajectoryParser().parse("md.xyz", text);

        assertEquals(2, trajectory.frameCount());
        assertTrue(trajectory.frame(0).lattice().a() >= 1.2);
        assertEquals("O", trajectory.frame(1).atoms().get(1).element());
    }

    @Test
    void readsXsfAnimation() {
        String text = """
                ANIMSTEPS 2
                PRIMVEC
                5.0 0.0 0.0
                0.0 5.0 0.0
                0.0 0.0 5.0
                PRIMCOORD 1
                2 1
                Si 0.0 0.0 0.0
                Si 1.25 1.25 1.25
                PRIMCOORD 2
                2 1
                Si 0.1 0.0 0.0
                Si 1.35 1.25 1.25
                """;

        CrystalTrajectory trajectory = new TrajectoryParser().parse("md.xsf", text);

        assertEquals(2, trajectory.frameCount());
        assertEquals(5.0, trajectory.frame(1).lattice().a(), 1.0e-6);
        assertEquals(0.1 / 5.0, trajectory.frame(1).atoms().get(0).x(), 1.0e-6);
    }

    @Test
    void readsLammpsDump() {
        String text = """
                ITEM: TIMESTEP
                0
                ITEM: NUMBER OF ATOMS
                2
                ITEM: BOX BOUNDS pp pp pp
                0.0 10.0
                0.0 10.0
                0.0 10.0
                ITEM: ATOMS id element x y z
                1 Si 0.0 0.0 0.0
                2 Si 2.5 2.5 2.5
                ITEM: TIMESTEP
                1
                ITEM: NUMBER OF ATOMS
                2
                ITEM: BOX BOUNDS pp pp pp
                0.0 10.0
                0.0 10.0
                0.0 10.0
                ITEM: ATOMS id element x y z
                1 Si 0.1 0.0 0.0
                2 Si 2.6 2.5 2.5
                """;

        CrystalTrajectory trajectory = new TrajectoryParser().parse("md.dump", text);

        assertEquals(2, trajectory.frameCount());
        assertEquals(10.0, trajectory.frame(0).lattice().a(), 1.0e-6);
        assertEquals(0.1 / 10.0, trajectory.frame(1).atoms().get(0).x(), 1.0e-6);
    }

    @Test
    void rejectsFramesWithDifferentAtomCounts() {
        String text = """
                1
                frame 1
                Si 0.0 0.0 0.0
                2
                frame 2
                Si 0.0 0.0 0.0
                Si 1.0 1.0 1.0
                """;

        assertThrows(IllegalArgumentException.class,
                () -> new TrajectoryParser().parse("bad.xyz", text));
    }

    @Test
    void supportsKnownExtensions() {
        TrajectoryParser parser = new TrajectoryParser();
        assertTrue(parser.supports("a.xyz"));
        assertTrue(parser.supports("a.EXTXYZ"));
        assertTrue(parser.supports("a.xsf"));
        assertTrue(parser.supports("a.lammpstrj"));
        assertTrue(parser.supports("a.dump"));
        assertTrue(!parser.supports("a.cif"));
    }

    @Test
    void keepsElementSymbolsForSingleLetterFrames() {
        String text = """
                1
                frame
                O 0.0 0.0 0.0
                """;
        CrystalTrajectory trajectory = new TrajectoryParser().parse("one.xyz", text);
        Crystal.Atom atom = trajectory.frame(0).atoms().get(0);
        assertEquals("O", atom.element());
    }
}
