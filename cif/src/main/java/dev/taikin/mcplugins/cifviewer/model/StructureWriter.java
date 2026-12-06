package dev.taikin.mcplugins.cifviewer.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Serializes a {@link Crystal} to CIF and POSCAR text. */
public final class StructureWriter {

    private StructureWriter() {
    }

    public static String toCif(Crystal crystal) {
        StringBuilder text = new StringBuilder();
        Lattice lattice = crystal.lattice();

        text.append("data_").append(cifToken(crystal.name())).append('\n');
        text.append("_chemical_formula_sum '").append(crystal.contents()).append("'\n");
        text.append("_cell_length_a ").append(number(lattice.a(), 6)).append('\n');
        text.append("_cell_length_b ").append(number(lattice.b(), 6)).append('\n');
        text.append("_cell_length_c ").append(number(lattice.c(), 6)).append('\n');
        text.append("_cell_angle_alpha ").append(number(lattice.alpha(), 6)).append('\n');
        text.append("_cell_angle_beta ").append(number(lattice.beta(), 6)).append('\n');
        text.append("_cell_angle_gamma ").append(number(lattice.gamma(), 6)).append('\n');
        text.append("_symmetry_space_group_name_H-M 'P 1'\n");
        text.append("_symmetry_Int_Tables_number 1\n");
        text.append("loop_\n");
        text.append("_space_group_symop_operation_xyz\n");
        text.append("'x, y, z'\n");

        boolean anyUij = crystal.atoms().stream().anyMatch(atom -> atom.uij() != null);
        text.append("loop_\n");
        text.append("_atom_site_label\n");
        text.append("_atom_site_type_symbol\n");
        text.append("_atom_site_fract_x\n");
        text.append("_atom_site_fract_y\n");
        text.append("_atom_site_fract_z\n");
        text.append("_atom_site_occupancy\n");
        text.append("_atom_site_charge\n");
        if (anyUij) {
            text.append("_atom_site_aniso_u_11\n");
            text.append("_atom_site_aniso_u_22\n");
            text.append("_atom_site_aniso_u_33\n");
            text.append("_atom_site_aniso_u_12\n");
            text.append("_atom_site_aniso_u_13\n");
            text.append("_atom_site_aniso_u_23\n");
        }

        Set<String> usedLabels = new HashSet<>();
        for (Crystal.Atom atom : crystal.atoms()) {
            String label = uniqueLabel(atom, usedLabels);
            text.append(quoteIfNeeded(label)).append(' ')
                    .append(atom.element()).append(' ')
                    .append(number(wrap(atom.x()), 8)).append(' ')
                    .append(number(wrap(atom.y()), 8)).append(' ')
                    .append(number(wrap(atom.z()), 8)).append(' ')
                    .append(number(atom.occupancy(), 4)).append(' ')
                    .append(atom.charge());
            double[] uij = atom.uij();
            if (anyUij) {
                if (uij == null) {
                    text.append(" ? ? ? ? ? ?");
                } else {
                    for (double value : uij) {
                        text.append(' ').append(number(value, 6));
                    }
                }
            }
            text.append('\n');
        }
        return text.toString();
    }

    public static String toPoscar(Crystal crystal) {
        StringBuilder text = new StringBuilder();
        Lattice lattice = crystal.lattice();
        text.append(crystal.name()).append('\n');
        text.append("1.0\n");
        appendVector(text, lattice.toCartesian(1.0, 0.0, 0.0));
        appendVector(text, lattice.toCartesian(0.0, 1.0, 0.0));
        appendVector(text, lattice.toCartesian(0.0, 0.0, 1.0));

        Map<String, List<Crystal.Atom>> byElement = new TreeMap<>();
        for (Crystal.Atom atom : crystal.atoms()) {
            byElement.computeIfAbsent(atom.element(), key -> new ArrayList<>()).add(atom);
        }
        StringBuilder symbols = new StringBuilder();
        StringBuilder counts = new StringBuilder();
        for (Map.Entry<String, List<Crystal.Atom>> entry : byElement.entrySet()) {
            appendToken(symbols, entry.getKey());
            appendToken(counts, Integer.toString(entry.getValue().size()));
        }
        text.append(symbols).append('\n');
        text.append(counts).append('\n');
        text.append("Direct\n");
        for (List<Crystal.Atom> atoms : byElement.values()) {
            for (Crystal.Atom atom : atoms) {
                text.append(number(wrap(atom.x()), 8)).append(' ')
                        .append(number(wrap(atom.y()), 8)).append(' ')
                        .append(number(wrap(atom.z()), 8)).append('\n');
            }
        }
        return text.toString();
    }

    public static String fileName(String requested, String format) {
        String base = requested == null ? "" : requested.trim();
        base = base.replaceAll("[^A-Za-z0-9._-]+", "_");
        base = base.replaceAll("^[._]+", "").replaceAll("[._]+$", "");
        if (base.isEmpty()) {
            base = "structure";
        }
        if (base.length() > 80) {
            base = base.substring(0, 80);
        }
        String extension = format.equalsIgnoreCase("cif") ? "cif" : "poscar";
        return base + "." + extension;
    }

    private static void appendToken(StringBuilder builder, String value) {
        if (!builder.isEmpty()) {
            builder.append(' ');
        }
        builder.append(value);
    }

    private static void appendVector(StringBuilder text, double[] vector) {
        text.append(' ').append(number(vector[0], 10)).append(' ')
                .append(number(vector[1], 10)).append(' ')
                .append(number(vector[2], 10)).append('\n');
    }

    private static String uniqueLabel(Crystal.Atom atom, Set<String> used) {
        String base = atom.label() == null || atom.label().isBlank() ? atom.element() : atom.label();
        String candidate = base;
        int suffix = 2;
        while (!used.add(candidate)) {
            candidate = base + suffix++;
        }
        return candidate;
    }

    private static String quoteIfNeeded(String value) {
        if (value.matches("[A-Za-z0-9_.\\-]+")) {
            return value;
        }
        return "'" + value.replace("'", "''") + "'";
    }

    private static String cifToken(String name) {
        String token = name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_.\\-]+", "_");
        return token.isEmpty() ? "structure" : token;
    }

    private static double wrap(double value) {
        double wrapped = value - Math.floor(value);
        return wrapped >= 1.0 ? 0.0 : wrapped;
    }

    private static String number(double value, int decimals) {
        double safe = Math.abs(value) < 5.0e-12 ? 0.0 : value;
        return String.format(Locale.ROOT, "%." + decimals + "f", safe);
    }
}
