package dev.yksir.bingomanhunt;

/** Per-card goals are independent of the number of cards required from each faction. */
public final class ManhuntGoals {
    public static final String HUNTER = "items:25", PREY = "lines:1";
    private ManhuntGoals() {}
    public static String validate(String value) {
        String[] parts = value.split(":");
        if (parts.length != 2 || !(parts[0].equals("items") || parts[0].equals("lines"))) throw new IllegalArgumentException("bingo_manhunt.error.goal");
        int count = Integer.parseInt(parts[1]), maximum = parts[0].equals("items") ? 25 : 12;
        if (count < 1 || count > maximum) throw new IllegalArgumentException("bingo_manhunt.error.range");
        return parts[0] + ":" + count;
    }
    public static String kind(String value) { return validate(value).split(":")[0]; }
    public static int count(String value) { return Integer.parseInt(validate(value).split(":")[1]); }
    public static String withKind(String value, String kind) { return validate(kind + ":" + Math.min(count(value), kind.equals("items") ? 25 : 12)); }
    public static java.util.List<String> choices() {
        var choices = new java.util.ArrayList<String>(); choices.add(HUNTER); choices.add(PREY);
        for (int i = 1; i <= 24; i++) choices.add("items:" + i);
        for (int i = 2; i <= 12; i++) choices.add("lines:" + i);
        return java.util.List.copyOf(choices);
    }
    public static Object nativeGoal(String value) {
        return BingoAccess.construct("me.jfenn.bingo.api.options.BingoGoal$" + (kind(value).equals("items") ? "Items" : "Lines"), new Class<?>[]{int.class}, count(value));
    }
    public static String fromNative(Object goal) {
        boolean items = goal.getClass().getSimpleName().equals("Items");
        return validate((items ? "items:" : "lines:") + BingoAccess.call(goal, items ? "getItems" : "getLines"));
    }
}
