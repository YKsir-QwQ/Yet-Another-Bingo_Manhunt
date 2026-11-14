package dev.yksir.bingomanhunt;

import me.jfenn.bingo.platform.*;
import org.joml.*;
import java.util.function.Supplier;

/** One local transform for every page, applied before Bingo's unchanged world rotation. */
public final class LobbyLayout {
    public static final float SCALE = 0.84f;
    public static final float TEXT_SCALE = 0.48f, MODE_TEXT_SCALE = 0.64f;
    public static final double GOAL_HEIGHT = 0.28;
    private static final ThreadLocal<Boolean> INITIALIZING = new ThreadLocal<>();
    private LobbyLayout() {}
    public static Vector3d anchor(Matrix4d matrix) {
        return matrix.get(0, 0) == -1 && matrix.get(1, 1) == 1 && matrix.get(2, 2) == -1
                ? new Vector3d(-0.5, 2, -0.95) : new Vector3d(0.5, 2, 0.05);
    }
    public static Vector3d goalPosition(Vector3d origin, int role) { return new Vector3d(origin).add(0, -0.78 - role * 0.36, 0); }
    public static <T> T duringInit(Supplier<T> initializer) {
        Boolean previous = INITIALIZING.get();
        INITIALIZING.set(true);
        try { return initializer.get(); }
        finally {
            if (previous == null) INITIALIZING.remove();
            else INITIALIZING.set(previous);
        }
    }
    public static Matrix4f transformation(Matrix4f original) {
        // Bingo 2.15.1's adapter getter returns identity, not the stored transform.
        // Scale the native matrix on its way into the setter, only for lobby initialization.
        return Boolean.TRUE.equals(INITIALIZING.get()) ? new Matrix4f().scaling(SCALE).mul(original) : original;
    }
    public static void compact(IEntity entity, Matrix4d matrix) {
        Vector3d anchor = anchor(matrix);
        entity.setPos(new Vector3d(entity.getPos()).sub(anchor).mul(SCALE).add(anchor));
        if (entity instanceof IInteractionEntity interaction) {
            interaction.setWidth(interaction.getWidth() * SCALE);
            interaction.setHeight(interaction.getHeight() * SCALE);
        }
    }
}
