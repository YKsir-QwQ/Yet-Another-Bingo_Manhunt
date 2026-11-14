package dev.yksir.bingomanhunt;

import java.lang.reflect.Proxy;
import java.util.*;
import me.jfenn.bingo.platform.*;
import org.joml.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LobbyLayoutTest {
    @SuppressWarnings("unchecked") private static <T> T entity(Class<T> type, Map<String, Object> values) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            // Match the pinned 26.3 adapter: transformation is write-only; its getter is identity.
            if (method.getName().equals("getTransformation")) return new Matrix4f();
            if (method.getName().equals("setTransformation")) { values.put("Transformation", LobbyLayout.transformation((Matrix4f) args[0])); return null; }
            if (method.getName().startsWith("get")) return values.get(method.getName().substring(3));
            if (method.getName().startsWith("set")) { values.put(method.getName().substring(3), args[0]); return null; }
            return null;
        });
    }
    @Test void displayCornersAndClickBoundsStayAlignedAtAllFourLobbyRotations() {
        for (int turn = 0; turn < 4; turn++) {
            Matrix4d world = new Matrix4d().translation(200, 70, -100).rotateY(turn * java.lang.Math.PI / 2);
            Matrix4d before = new Matrix4d(world);
            Vector3d center = new Vector3d(2.0, 0.9, 0.05); float width = 2.1f, height = 0.43f;
            var display = new HashMap<String, Object>(); display.put("Pos", new Vector3d(center).add(-width / 2, 0, -0.051));
            IBlockDisplayEntity background = entity(IBlockDisplayEntity.class, display);
            LobbyLayout.duringInit(() -> { background.setTransformation(new Matrix4f().scale(width, height, 0.05f)); return null; });
            var click = new HashMap<String, Object>(); click.put("Pos", new Vector3d(center).add(0, 0, -width / 2)); click.put("Width", width); click.put("Height", height);
            LobbyLayout.compact(background, world);
            LobbyLayout.compact(entity(IInteractionEntity.class, click), world);
            Matrix4f transform = (Matrix4f) display.get("Transformation");
            assertEquals((float) click.get("Width"), transform.m00(), 0.00001);
            assertEquals((float) click.get("Height"), transform.m11(), 0.00001);
            assertEquals(0.05f * LobbyLayout.SCALE, transform.m22(), 0.00001, "Thin backgrounds must not become cubes");
            Vector3d displayCorner = world.transformPosition(new Vector3d((Vector3d) display.get("Pos")).add(0, 0, 0.051 * LobbyLayout.SCALE));
            Vector3d clickCorner = world.transformPosition(new Vector3d((Vector3d) click.get("Pos")).add(-(float) click.get("Width") / 2, 0, (float) click.get("Width") / 2));
            assertTrue(displayCorner.distance(clickCorner) < 0.00001);
            assertEquals(before, world, "Compaction cannot change native rotation detection");
        }
    }
    @Test void redrawsStartFromNativeEntityGeometryAndDoNotAccumulateScale() {
        var values = new HashMap<String, Object>(); ITextDisplayEntity display = entity(ITextDisplayEntity.class, values);
        Vector3d expected = null;
        for (int redraw = 0; redraw < 8; redraw++) {
            LobbyLayout.duringInit(() -> {
                display.setPos(new Vector3d(4, -1, 0.05)); display.setTransformation(new Matrix4f().scale(0.7f)); return null;
            });
            LobbyLayout.compact(display, new Matrix4d());
            if (expected == null) expected = new Vector3d(display.getPos());
            assertEquals(expected, display.getPos()); assertEquals(0.7f * LobbyLayout.SCALE, ((Matrix4f) values.get("Transformation")).m00(), 0.00001);
        }
    }
    @Test void nativeOffsetsAndRotationsArePreservedWithoutMutatingTheInputMatrix() {
        Matrix4f original = new Matrix4f().translation(0.2f, 0.1f, -0.03f).rotateY(0.4f).scale(2.1f, 0.43f, 0.05f);
        Matrix4f before = new Matrix4f(original);
        Matrix4f compact = LobbyLayout.duringInit(() -> LobbyLayout.transformation(original));
        for (Vector3f corner : List.of(new Vector3f(), new Vector3f(1, 1, 0), new Vector3f(1, 0, 1))) {
            Vector3f expected = original.transformPosition(new Vector3f(corner)).mul(LobbyLayout.SCALE);
            assertTrue(expected.distance(compact.transformPosition(new Vector3f(corner))) < 0.00001);
        }
        assertEquals(before, original);
    }
    @Test void nestedOrFailedMenuInitializersNeverResizeUnrelatedDisplays() {
        Matrix4f otherDisplay = new Matrix4f().scale(3, 2, 0.05f);
        assertSame(otherDisplay, LobbyLayout.transformation(otherDisplay));
        assertThrows(IllegalStateException.class, () -> LobbyLayout.duringInit(() -> {
            assertThrows(IllegalArgumentException.class, () -> LobbyLayout.duringInit(() -> { throw new IllegalArgumentException(); }));
            assertEquals(3 * LobbyLayout.SCALE, LobbyLayout.transformation(otherDisplay).m00(), 0.00001);
            throw new IllegalStateException();
        }));
        assertSame(otherDisplay, LobbyLayout.transformation(otherDisplay));
        LobbyLayout.duringInit(() -> null);
        assertSame(otherDisplay, LobbyLayout.transformation(otherDisplay));
    }
    @Test void factionGoalsFitAboveTheActualNativeTimerTitleWithGaps() {
        // Bingo 2.15.1 registerGoal passes y=-0.1 to registerCardGoal; Timer's title occupies [-1.6,-1.3].
        Vector3d origin = new Vector3d(0, -0.1, 0);
        var hunter = LobbyLayout.goalPosition(origin, 0); var prey = LobbyLayout.goalPosition(origin, 1);
        assertEquals(-0.6, hunter.y + LobbyLayout.GOAL_HEIGHT, 0.00001);
        assertEquals(-0.6, LobbyFeatures.position(new Vector3d(), 0).y + 0.43, 0.00001, "First row matches the native player-items button top");
        assertTrue(hunter.y - (prey.y + LobbyLayout.GOAL_HEIGHT) >= 0.05);
        assertTrue(prey.y - (-1.3) >= 0.05);
        assertTrue(-0.5 - (hunter.y + LobbyLayout.GOAL_HEIGHT) >= 0.05);
        assertTrue(LobbyLayout.MODE_TEXT_SCALE > LobbyLayout.TEXT_SCALE);
    }
}
