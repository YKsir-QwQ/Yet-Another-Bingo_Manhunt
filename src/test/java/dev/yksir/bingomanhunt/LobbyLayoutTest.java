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
            display.put("Transformation", new Matrix4f().scale(width, height, 0.05f));
            var click = new HashMap<String, Object>(); click.put("Pos", new Vector3d(center).add(0, 0, -width / 2)); click.put("Width", width); click.put("Height", height);
            LobbyLayout.compact(entity(IBlockDisplayEntity.class, display), world);
            LobbyLayout.compact(entity(IInteractionEntity.class, click), world);
            Matrix4f transform = (Matrix4f) display.get("Transformation");
            assertEquals((float) click.get("Width"), transform.m00(), 0.00001);
            assertEquals((float) click.get("Height"), transform.m11(), 0.00001);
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
            display.setPos(new Vector3d(4, -1, 0.05)); display.setTransformation(new Matrix4f().scale(0.7f));
            LobbyLayout.compact(display, new Matrix4d());
            if (expected == null) expected = new Vector3d(display.getPos());
            assertEquals(expected, display.getPos()); assertEquals(0.7f * LobbyLayout.SCALE, display.getTransformation().m00(), 0.00001);
        }
    }
    @Test void factionGoalsFitAboveTheActualNativeTimerTitleWithGaps() {
        // Bingo 2.15.1 registerGoal passes y=-0.1 to registerCardGoal; Timer's title occupies [-1.6,-1.3].
        Vector3d origin = new Vector3d(0, -0.1, 0);
        var hunter = LobbyLayout.goalPosition(origin, 0); var prey = LobbyLayout.goalPosition(origin, 1);
        assertTrue(hunter.y - (prey.y + LobbyLayout.GOAL_HEIGHT) >= 0.05);
        assertTrue(prey.y - (-1.3) >= 0.05);
        assertTrue(-0.5 - (hunter.y + LobbyLayout.GOAL_HEIGHT) >= 0.05);
        assertTrue(LobbyLayout.MODE_TEXT_SCALE > LobbyLayout.TEXT_SCALE);
    }
}
