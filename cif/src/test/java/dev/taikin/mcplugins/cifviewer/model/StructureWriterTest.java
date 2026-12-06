package dev.taikin.mcplugins.cifviewer.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.taikin.mcplugins.cifviewer.cif.CifParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class StructureWriterTest {

    private static Crystal sample() {
        Lattice lattice = Lattice.fromCell(5.43, 5.43, 5.43, 90.0, 90.0, 90.0);
        return new Crystal("Si diamond", lattice, List.of(
                new Crystal.Atom("Si", 0.0, 0.0, 0.0, 1.0, 0, "Si1"),
                new Crystal.Atom("Si", 0.25, 0.25, 0.25, 1.0, 0, "Si2")));
    }

    @Test
    void cifRoundTripsThroughParser() {
        Crystal original = sample();
        String text = StructureWriter.toCif(original);

        Crystal parsed = new CifParser().parse("roundtrip", text);

        assertEquals(original.atoms().size(), parsed.atoms().size());
        assertEquals(5.43, parsed.lattice().a(), 1.0e-4);
        for (int index = 0; index < original.atoms().size(); index++) {
            Crystal.Atom expected = original.atoms().get(index);
            Crystal.Atom actual = parsed.atoms().get(index);
            assertEquals(expected.element(), actual.element());
            assertEquals(expected.x(), actual.x(), 1.0e-6);
            assertEquals(expected.y(), actual.y(), 1.0e-6);
            assertEquals(expected.z(), actual.z(), 1.0e-6);
        }
    }

    @Test
    void poscarHasVectorsSpeciesAndCoordinates() {
        String[] lines = StructureWriter.toPoscar(sample()).split("\n");

        assertEquals("Si diamond", lines[0]);
        assertEquals("1.0", lines[1]);
        assertTrue(lines[2].contains("5.4300000000"));
        assertEquals("Si", lines[5]);
        assertEquals("2", lines[6]);
        assertEquals("Direct", lines[7]);
        assertEquals(10, lines.length);
    }

    @Test
    void supercellMultipliesAtomsAndLattice() {
        Crystal supercell = SupercellBuilder.build(sample(), 2, 1, 3);

        assertEquals(12, supercell.atoms().size());
        assertEquals(5.43 * 2.0, supercell.lattice().a(), 1.0e-6);
        assertEquals(5.43 * 3.0, supercell.lattice().c(), 1.0e-6);
        for (Crystal.Atom atom : supercell.atoms()) {
            assertTrue(atom.x() >= 0.0 && atom.x() < 1.0);
            assertTrue(atom.y() >= 0.0 && atom.y() < 1.0);
            assertTrue(atom.z() >= 0.0 && atom.z() < 1.0);
        }
    }

    @Test
    void fileNameIsSanitized() {
        assertEquals("Si_diamond.cif", StructureWriter.fileName("Si diamond", "cif"));
        assertEquals("structure.poscar", StructureWriter.fileName("  ", "poscar"));
        assertEquals("a_b.cif", StructureWriter.fileName("../../a b", "cif"));
    }
}
