package net.donila.friend.tape;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * An area in words: «5 на 5 на 3», «стена 7х3», «лестница вниз 10». Sizes are width, length and height;
 * the width goes to the sides of the look, the length goes away from the player.
 */
public record Measure(Form form, int wide, int far, int high) {
    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private static final int USUAL = 5;

    public enum Form {
        BOX("участок"),
        FLOOR("пол"),
        WALL("стена"),
        WALLS("стены"),
        ROOF("крыша"),
        STAIRS("лестница вниз"),
        SHAFT("колодец");

        public final String word;

        Form(String word) {
            this.word = word;
        }

        /** These two can only be dug. */
        public boolean dug() {
            return this == STAIRS || this == SHAFT;
        }
    }

    /** @return {@code null} when neither a size nor a form is named */
    public static Measure of(String words, int number) {
        String clean = words == null ? "" : words.toLowerCase(Locale.ROOT).replace('ё', 'е');
        List<Integer> n = new ArrayList<>();
        Matcher found = NUMBER.matcher(clean);
        while (found.find() && n.size() < 3) {
            n.add(found.group().length() > 4 ? 9999 : Integer.parseInt(found.group()));
        }
        if (n.isEmpty() && number > 0) {
            n.add(number);
        }
        Form form = form(clean);
        if (n.isEmpty() && (form == null || form == Form.BOX)) {
            return null;
        }
        form = form == null ? Form.BOX : form;
        int a = n.isEmpty() ? USUAL : n.get(0);
        int b = n.size() > 1 ? n.get(1) : 0;
        int c = n.size() > 2 ? n.get(2) : 0;
        return switch (form) {
            case FLOOR -> new Measure(form, a, b > 0 ? b : a, 1);
            case WALL -> new Measure(form, a, 1, b > 0 ? b : 3);
            case WALLS -> new Measure(form, a, b > 0 ? b : a, c > 0 ? c : 3);
            case ROOF -> new Measure(form, a, b > 0 ? b : a, 1);
            case STAIRS -> new Measure(form, b > 0 ? a : 1, 1, b > 0 ? b : a);
            case SHAFT -> new Measure(form, 1, 1, Math.max(a, Math.max(b, c)));
            default -> new Measure(form, a, b > 0 ? b : a, c > 0 ? c : n.size() > 1 && number > 0 ? number : b > 0 ? 1 : a);
        };
    }

    private static Form form(String words) {
        if (words.contains("лестниц") || words.contains("ступен")) return Form.STAIRS;
        if (words.contains("колод") || words.contains("ствол") || words.contains("в один блок")) return Form.SHAFT;
        if (words.contains("крыш")) return Form.ROOF;
        if (words.contains("стены") || words.contains("коробк") || words.contains("комнат") || words.contains("стен") && words.contains("вокруг")) return Form.WALLS;
        if (words.contains("стен") || words.contains("забор")) return Form.WALL;
        if (words.matches(".*(^|[^а-я])пол([^а-я]|$).*") || words.contains("площадк") || words.contains("полик")) return Form.FLOOR;
        return words.contains("ям") || words.contains("участ") || words.contains("куб") ? Form.BOX : null;
    }

    /**
     * @param at the first cell: for digging the block the player looks at, for building the free cell above it
     * @param digs a pit goes down from the first cell, a building goes up
     */
    public List<Area.Part> parts(BlockPos at, Direction ahead, boolean digs) {
        Direction side = ahead.getClockWise();
        BlockPos left = at.relative(side, -((this.wide - 1) / 2));
        BlockPos right = left.relative(side, this.wide - 1);
        BlockPos end = right.relative(ahead, this.far - 1);
        int up = digs ? -(this.high - 1) : this.high - 1;
        List<Area.Part> parts = new ArrayList<>();
        switch (this.form) {
            case WALLS -> {
                BlockPos back = left.relative(ahead, this.far - 1);
                parts.add(Area.Part.of(left, right.above(up)));
                if (this.far > 1) {
                    parts.add(Area.Part.of(back, end.above(up)));
                }
                if (this.far > 2) {
                    parts.add(Area.Part.of(left.relative(ahead), back.relative(ahead, -1).above(up)));
                    if (this.wide > 1) {
                        parts.add(Area.Part.of(right.relative(ahead), end.relative(ahead, -1).above(up)));
                    }
                }
            }
            case ROOF -> {
                // Two slopes of single blocks that meet over the middle.
                for (int step = 0; step * 2 < this.wide; step++) {
                    BlockPos one = left.relative(side, step).above(step);
                    BlockPos other = right.relative(side, -step).above(step);
                    parts.add(Area.Part.of(one, one.relative(ahead, this.far - 1)));
                    if (!other.equals(one)) {
                        parts.add(Area.Part.of(other, other.relative(ahead, this.far - 1)));
                    }
                }
            }
            case STAIRS -> {
                for (int step = 0; step < this.high; step++) {
                    BlockPos from = left.relative(ahead, step).below(step);
                    parts.add(Area.Part.of(from, from.relative(side, this.wide - 1).above(Math.min(step, 2))));
                }
            }
            default -> parts.add(Area.Part.of(left, end.above(up)));
        }
        return parts;
    }

    public String words() {
        return switch (this.form) {
            case STAIRS -> "лестница вниз, ступеней " + this.high;
            case SHAFT -> "колодец в один блок, глубина " + this.high;
            case WALL -> "стена " + this.wide + "×" + this.high;
            case FLOOR -> "пол " + this.wide + "×" + this.far;
            case ROOF -> "крыша " + this.wide + "×" + this.far;
            default -> this.form.word + " " + this.wide + "×" + this.far + "×" + this.high;
        };
    }
}
