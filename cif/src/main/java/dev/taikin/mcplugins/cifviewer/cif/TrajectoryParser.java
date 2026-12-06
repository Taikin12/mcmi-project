package dev.taikin.mcplugins.cifviewer.cif;

import dev.taikin.mcplugins.cifviewer.model.Crystal;
import dev.taikin.mcplugins.cifviewer.model.CrystalTrajectory;
import dev.taikin.mcplugins.cifviewer.model.Lattice;
import dev.taikin.miviewer.common.ElementInfo;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parses multi-frame structure files: extended XYZ (ASE), XSF with ANIMSTEPS,
 * and LAMMPS dump (text).
 */
public final class TrajectoryParser {

    private static final int MAX_FRAMES = 2000;
    private static final int MAX_ATOMS = 20000;

    public CrystalTrajectory parse(String name, String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("ファイルが空です。");
        }
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".xsf")) {
            return parseXsf(name, text);
        }
        if (lower.endsWith(".dump") || lower.endsWith(".lammpstrj") || lower.endsWith(".lammps")) {
            return parseDump(name, text);
        }
        return parseXyz(name, text);
    }

    public boolean supports(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        return lower.endsWith(".xyz") || lower.endsWith(".extxyz")
                || lower.endsWith(".xsf") || lower.endsWith(".dump")
                || lower.endsWith(".lammpstrj") || lower.endsWith(".lammps");
    }

    // ---------------------------------------------------------------- extxyz

    private record Cartesian(String element, double x, double y, double z) {
    }

    private CrystalTrajectory parseXyz(String name, String text) {
        String[] lines = text.split("\\R", -1);
        List<Crystal> frames = new ArrayList<>();
        int index = 0;
        while (index < lines.length) {
            while (index < lines.length && lines[index].isBlank()) {
                index++;
            }
            if (index >= lines.length) {
                break;
            }
            int atomCount;
            try {
                atomCount = Integer.parseInt(lines[index].trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("XYZ の原子数行を読めません: " + lines[index]);
            }
            if (atomCount <= 0 || atomCount > MAX_ATOMS) {
                throw new IllegalArgumentException("XYZ の原子数が不正です: " + atomCount);
            }
            index++;
            if (index >= lines.length) {
                throw new IllegalArgumentException("XYZ のコメント行がありません。");
            }
            Lattice lattice = parseXyzLattice(lines[index++]);

            List<Cartesian> cartesian = new ArrayList<>(atomCount);
            List<String> labels = new ArrayList<>(atomCount);
            for (int atomIndex = 0; atomIndex < atomCount; atomIndex++, index++) {
                if (index >= lines.length) {
                    throw new IllegalArgumentException("XYZ の原子行が途中で終わっています。");
                }
                String[] parts = lines[index].trim().split("\\s+");
                if (parts.length < 4) {
                    throw new IllegalArgumentException("XYZ の原子行が不正です（" + (index + 1) + " 行目）。");
                }
                String element = ElementInfo.leadingElement(parts[0]);
                if (element == null) {
                    throw new IllegalArgumentException("元素を解釈できません: " + parts[0]);
                }
                cartesian.add(new Cartesian(element,
                        Double.parseDouble(parts[1]),
                        Double.parseDouble(parts[2]),
                        Double.parseDouble(parts[3])));
                labels.add(parts[0]);
            }

            double originX = 0.0;
            double originY = 0.0;
            double originZ = 0.0;
            if (lattice == null) {
                double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY,
                        minZ = Double.POSITIVE_INFINITY;
                double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY,
                        maxZ = Double.NEGATIVE_INFINITY;
                for (Cartesian position : cartesian) {
                    minX = Math.min(minX, position.x());
                    minY = Math.min(minY, position.y());
                    minZ = Math.min(minZ, position.z());
                    maxX = Math.max(maxX, position.x());
                    maxY = Math.max(maxY, position.y());
                    maxZ = Math.max(maxZ, position.z());
                }
                double margin = 4.0;
                double sizeX = Math.max(1.0, maxX - minX + margin);
                double sizeY = Math.max(1.0, maxY - minY + margin);
                double sizeZ = Math.max(1.0, maxZ - minZ + margin);
                lattice = Lattice.fromMatrix(new double[][] {
                    {sizeX, 0.0, 0.0},
                    {0.0, sizeY, 0.0},
                    {0.0, 0.0, sizeZ}
                });
                originX = minX - margin / 2.0;
                originY = minY - margin / 2.0;
                originZ = minZ - margin / 2.0;
            }
            List<Crystal.Atom> atoms = new ArrayList<>(atomCount);
            for (int atomIndex = 0; atomIndex < atomCount; atomIndex++) {
                Cartesian position = cartesian.get(atomIndex);
                double[] fractional = lattice.toFractional(
                        position.x() - originX, position.y() - originY, position.z() - originZ);
                atoms.add(new Crystal.Atom(position.element(),
                        wrap(fractional[0]), wrap(fractional[1]), wrap(fractional[2]),
                        1.0, 0, labels.get(atomIndex)));
            }
            frames.add(new Crystal(name, lattice, atoms));
            if (frames.size() > MAX_FRAMES) {
                throw new IllegalArgumentException("フレーム数が多すぎます（上限 " + MAX_FRAMES + "）。");
            }
        }
        if (frames.isEmpty()) {
            throw new IllegalArgumentException("フレームが見つかりません。");
        }
        return new CrystalTrajectory(name, frames);
    }

    private Lattice parseXyzLattice(String comment) {
        String latticeText = null;
        int marker = comment.indexOf("Lattice=");
        if (marker < 0) {
            return null;
        }
        int cursor = marker + "Lattice=".length();
        if (cursor < comment.length() && comment.charAt(cursor) == '"') {
            int closing = comment.indexOf('"', cursor + 1);
            if (closing < 0) {
                throw new IllegalArgumentException("Lattice= の引用符が閉じていません。");
            }
            latticeText = comment.substring(cursor + 1, closing);
        } else {
            int end = comment.indexOf(' ', cursor);
            latticeText = end < 0 ? comment.substring(cursor) : comment.substring(cursor, end);
        }
        String[] parts = latticeText.trim().split("[,\\s]+");
        if (parts.length != 9) {
            throw new IllegalArgumentException("Lattice= の値が 9 個ではありません。");
        }
        double[] values = new double[9];
        for (int i = 0; i < 9; i++) {
            values[i] = Double.parseDouble(parts[i]);
        }
        return Lattice.fromMatrix(new double[][] {
            {values[0], values[1], values[2]},
            {values[3], values[4], values[5]},
            {values[6], values[7], values[8]}
        });
    }

    // ------------------------------------------------------------------- XSF

    private CrystalTrajectory parseXsf(String name, String text) {
        String[] lines = text.split("\\R", -1);
        List<Crystal> frames = new ArrayList<>();
        Lattice lattice = null;
        List<Crystal.Atom> current = null;
        boolean animation = false;
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\s+");
            String keyword = parts[0].toUpperCase(Locale.ROOT);
            switch (keyword) {
                case "ANIMSTEPS" -> animation = true;
                case "ATOMS" -> {
                    current = flush(name, lattice, current, frames);
                    current = new ArrayList<>();
                }
                case "PRIMVEC", "CONVVEC" -> {
                    if (index + 3 >= lines.length) {
                        throw new IllegalArgumentException("XSF の格子ベクトルが不足しています。");
                    }
                    double[][] matrix = new double[3][3];
                    for (int row = 0; row < 3; row++) {
                        index++;
                        String[] vector = lines[index].trim().split("\\s+");
                        if (vector.length < 3) {
                            throw new IllegalArgumentException("XSF の格子ベクトル行が不正です。");
                        }
                        for (int column = 0; column < 3; column++) {
                            matrix[row][column] = Double.parseDouble(vector[column]);
                        }
                    }
                    lattice = Lattice.fromMatrix(matrix);
                }
                case "PRIMCOORD", "CONVCOORD" -> {
                    current = flush(name, lattice, current, frames);
                    index++;
                    if (index >= lines.length) {
                        throw new IllegalArgumentException("XSF の原子数行がありません。");
                    }
                    int count = Integer.parseInt(lines[index].trim().split("\\s+")[0]);
                    current = new ArrayList<>(count);
                    for (int atomIndex = 0; atomIndex < count; atomIndex++) {
                        index++;
                        current.add(parseXsfAtom(lines[index], lattice, atomIndex));
                    }
                }
                default -> {
                    if (current != null && parts.length >= 4 && Character.isLetterOrDigit(parts[0].charAt(0))) {
                        current.add(parseXsfAtom(line, lattice, current.size()));
                    }
                }
            }
        }
        flush(name, lattice, current, frames);
        if (frames.isEmpty()) {
            throw new IllegalArgumentException("XSF にフレームがありません。");
        }
        if (!animation && frames.size() > 1) {
            return new CrystalTrajectory(name, List.of(frames.get(0)));
        }
        return new CrystalTrajectory(name, frames);
    }

    private List<Crystal.Atom> flush(String name, Lattice lattice, List<Crystal.Atom> current,
            List<Crystal> frames) {
        if (current != null && !current.isEmpty()) {
            if (lattice == null) {
                throw new IllegalArgumentException("XSF に格子情報がありません。");
            }
            frames.add(new Crystal(name, lattice, current));
            if (frames.size() > MAX_FRAMES) {
                throw new IllegalArgumentException("フレーム数が多すぎます（上限 " + MAX_FRAMES + "）。");
            }
        }
        return null;
    }

    private Crystal.Atom parseXsfAtom(String line, Lattice lattice, int atomIndex) {
        if (lattice == null) {
            throw new IllegalArgumentException("XSF の座標より前に格子ベクトルが必要です。");
        }
        String[] parts = line.trim().split("\\s+");
        if (parts.length < 4) {
            throw new IllegalArgumentException("XSF の原子行が不正です。");
        }
        String element = ElementInfo.leadingElement(parts[0]);
        if (element == null) {
            try {
                element = ElementInfo.symbol(Integer.parseInt(parts[0]));
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        if (element == null) {
            throw new IllegalArgumentException("XSF の元素を解釈できません: " + parts[0]);
        }
        double[] fractional = lattice.toFractional(
                Double.parseDouble(parts[1]),
                Double.parseDouble(parts[2]),
                Double.parseDouble(parts[3]));
        return new Crystal.Atom(element,
                wrap(fractional[0]), wrap(fractional[1]), wrap(fractional[2]),
                1.0, 0, element + (atomIndex + 1));
    }

    // ----------------------------------------------------------- LAMMPS dump

    private CrystalTrajectory parseDump(String name, String text) {
        String[] lines = text.split("\\R", -1);
        List<Crystal> frames = new ArrayList<>();
        for (int index = 0; index < lines.length; index++) {
            if (!lines[index].trim().equals("ITEM: TIMESTEP")) {
                continue;
            }
            int cursor = skipUntil(lines, index + 1, "ITEM: NUMBER OF ATOMS");
            if (cursor >= lines.length) {
                break;
            }
            int atomCount = Integer.parseInt(lines[cursor + 1].trim());
            cursor = skipUntil(lines, cursor + 2, "ITEM: BOX BOUNDS");
            if (cursor >= lines.length) {
                break;
            }
            double[][] bounds = new double[3][2];
            for (int axis = 0; axis < 3; axis++) {
                String[] parts = lines[cursor + 1 + axis].trim().split("\\s+");
                bounds[axis][0] = Double.parseDouble(parts[0]);
                bounds[axis][1] = Double.parseDouble(parts[1]);
            }
            cursor += 4;
            if (cursor >= lines.length || !lines[cursor].trim().startsWith("ITEM: ATOMS")) {
                throw new IllegalArgumentException("LAMMPS dump の ATOMS 行がありません。");
            }
            String[] columns = lines[cursor].trim().substring("ITEM: ATOMS".length()).trim().split("\\s+");
            Map<String, Integer> columnIndex = new LinkedHashMap<>();
            for (int column = 0; column < columns.length; column++) {
                columnIndex.put(columns[column], column);
            }
            int elementColumn = firstColumn(columnIndex, "element", "type_symbol");
            int xColumn = firstColumn(columnIndex, "x", "xu", "xs", "xsu");
            int yColumn = firstColumn(columnIndex, "y", "yu", "ys", "ysu");
            int zColumn = firstColumn(columnIndex, "z", "zu", "zs", "zsu");
            if (xColumn < 0 || yColumn < 0 || zColumn < 0) {
                throw new IllegalArgumentException("LAMMPS dump に x, y, z 列がありません。");
            }
            double[] lengths = {
                bounds[0][1] - bounds[0][0],
                bounds[1][1] - bounds[1][0],
                bounds[2][1] - bounds[2][0]
            };
            Lattice lattice = Lattice.fromCell(lengths[0], lengths[1], lengths[2], 90.0, 90.0, 90.0);
            List<Crystal.Atom> atoms = new ArrayList<>(atomCount);
            for (int atomIndex = 0; atomIndex < atomCount; atomIndex++) {
                cursor++;
                if (cursor >= lines.length) {
                    throw new IllegalArgumentException("LAMMPS dump の原子行が途中で終わっています。");
                }
                String[] parts = lines[cursor].trim().split("\\s+");
                String element = resolveDumpElement(parts, elementColumn);
                double x = Double.parseDouble(parts[xColumn]) - bounds[0][0];
                double y = Double.parseDouble(parts[yColumn]) - bounds[1][0];
                double z = Double.parseDouble(parts[zColumn]) - bounds[2][0];
                double[] fractional = lattice.toFractional(x, y, z);
                atoms.add(new Crystal.Atom(element,
                        wrap(fractional[0]), wrap(fractional[1]), wrap(fractional[2]),
                        1.0, 0, element + (atomIndex + 1)));
            }
            frames.add(new Crystal(name, lattice, atoms));
            if (frames.size() > MAX_FRAMES) {
                throw new IllegalArgumentException("フレーム数が多すぎます（上限 " + MAX_FRAMES + "）。");
            }
            index = cursor;
        }
        if (frames.isEmpty()) {
            throw new IllegalArgumentException("LAMMPS dump にフレームがありません。");
        }
        return new CrystalTrajectory(name, frames);
    }

    private String resolveDumpElement(String[] parts, int elementColumn) {
        if (elementColumn >= 0 && elementColumn < parts.length) {
            String element = ElementInfo.leadingElement(parts[elementColumn]);
            if (element != null) {
                return element;
            }
        }
        return "X";
    }

    private int firstColumn(Map<String, Integer> columns, String... names) {
        for (String name : names) {
            Integer index = columns.get(name);
            if (index != null) {
                return index;
            }
        }
        return -1;
    }

    private int skipUntil(String[] lines, int index, String prefix) {
        while (index < lines.length && !lines[index].trim().startsWith(prefix)) {
            index++;
        }
        return index;
    }

    private static double wrap(double value) {
        double wrapped = value - Math.floor(value);
        return wrapped >= 1.0 ? 0.0 : wrapped;
    }
}
