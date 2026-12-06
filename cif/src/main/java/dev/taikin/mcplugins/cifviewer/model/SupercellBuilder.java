package dev.taikin.mcplugins.cifviewer.model;

import java.util.ArrayList;
import java.util.List;

/** Builds a periodic supercell from a crystal and a repeat count along a, b and c. */
public final class SupercellBuilder {

    private static final long MAX_ATOMS = 200_000L;

    private SupercellBuilder() {
    }

    public static Crystal build(Crystal source, int repeatX, int repeatY, int repeatZ) {
        if (repeatX < 1 || repeatY < 1 || repeatZ < 1) {
            throw new IllegalArgumentException("繰り返し数は 1 以上で指定してください。");
        }
        if (repeatX == 1 && repeatY == 1 && repeatZ == 1) {
            return source;
        }
        long count = (long) source.atoms().size() * repeatX * repeatY * repeatZ;
        if (count > MAX_ATOMS) {
            throw new IllegalArgumentException("超胞が大きすぎます（" + count + " 原子）。");
        }

        Lattice lattice = source.lattice();
        double[] a = lattice.toCartesian(1.0, 0.0, 0.0);
        double[] b = lattice.toCartesian(0.0, 1.0, 0.0);
        double[] c = lattice.toCartesian(0.0, 0.0, 1.0);
        Lattice superLattice = Lattice.fromMatrix(new double[][] {
            {a[0] * repeatX, a[1] * repeatX, a[2] * repeatX},
            {b[0] * repeatY, b[1] * repeatY, b[2] * repeatY},
            {c[0] * repeatZ, c[1] * repeatZ, c[2] * repeatZ}
        });

        List<Crystal.Atom> atoms = new ArrayList<>((int) count);
        for (int i = 0; i < repeatX; i++) {
            for (int j = 0; j < repeatY; j++) {
                for (int k = 0; k < repeatZ; k++) {
                    for (Crystal.Atom atom : source.atoms()) {
                        atoms.add(new Crystal.Atom(
                                atom.element(),
                                (atom.x() + i) / repeatX,
                                (atom.y() + j) / repeatY,
                                (atom.z() + k) / repeatZ,
                                atom.occupancy(),
                                atom.charge(),
                                atom.label(),
                                atom.uij()));
                    }
                }
            }
        }
        return new Crystal(source.name() + " " + repeatX + "x" + repeatY + "x" + repeatZ,
                superLattice, atoms);
    }
}
