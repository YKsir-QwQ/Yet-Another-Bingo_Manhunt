package dev.yksir.bingomanhunt;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;

/** Validate the client's Kotlin injection points against the actual Bingo jar without creating a window. */
final class ClientMixinContractTest {
    private static final String BASE = "me/jfenn/bingo/client/common/";
    private static final String HUD = BASE + "hud/";
    private static final String SCREEN = HUD + "screen/BingoHudScreen";
    private static final String DRAW = "Lme/jfenn/bingo/client/platform/renderer/IDrawService;";
    private static final String CARD = "L" + BASE + "state/ClientCard;";
    private static final String TILE = "Lme/jfenn/bingo/common/map/CardTile;";

    @Test void sidebarAndCardSelection() throws IOException {
        ClassNode screen = read(SCREEN);
        for (String field : List.of("helper", "buttonFactory", "isClosing", "gameOver", "sidebarX",
                "sidebarWidth", "lastButtonY", "messagesWidget", "state", "cardsWidget"))
            assertTrue(screen.fields.stream().anyMatch(f -> f.name.equals(field)), field);
        method(screen, "init", "()V");
        method(screen, "updatePositions", "()V");
        method(screen, "render", "(" + DRAW + "IIF)V");
        var click = method(screen, "cardsWidget$lambda$1", "(L" + SCREEN + ";" + CARD + ")Z");
        assertNotEquals(0, click.access & Opcodes.ACC_STATIC);

        ClassNode widget = read(HUD + "screen/BingoCardsWidget");
        assertTrue(widget.fields.stream().anyMatch(f -> f.name.equals("interpolateKey") && f.desc.equals("Ljava/lang/String;")));
        assertTrue(widget.fields.stream().anyMatch(f -> f.name.equals("targetScrollX") && f.desc.equals("F")));
        invocation(method(widget, "viewsWithPositions", "(Lkotlin/jvm/functions/Function4;)V"),
                "kotlin/collections/CollectionsKt", "sortedWith", "(Ljava/lang/Iterable;Ljava/util/Comparator;)Ljava/util/List;");
        ClassNode controller = read(HUD + "BingoHudController");
        assertTrue(controller.fields.stream().anyMatch(f -> f.name.equals("config") && f.desc.equals("Lme/jfenn/bingo/common/config/BingoConfig;")));
        method(controller, "getCardPos", "()Lkotlin/Pair;");
    }

    @Test void sealedTileRenderingAndTooltip() throws IOException {
        method(read(HUD + "card/ClientCardManager"), "updateCards", "()V");
        invocation(method(read(HUD + "card/ClientCardBufferRenderer"), "drawCard", "(" + DRAW + CARD + ")V"),
                HUD + "card/CardTileRenderer", "renderTile", "(" + DRAW + TILE + "II)V");
        var tooltip = method(read(HUD + "card/ClientCardRenderer"), "drawTooltip", "(" + DRAW + CARD + TILE + "III)V");
        assertTrue(tooltip.localVariables.stream().anyMatch(v -> v.name.equals("tooltip") && v.desc.equals("Ljava/util/List;")),
                "SealTooltipMixin needs the named local tooltip");
    }

    private static ClassNode read(String name) throws IOException {
        try (var stream = ClientMixinContractTest.class.getResourceAsStream("/" + name + ".class")) {
            assertNotNull(stream, name);
            var node = new ClassNode();
            new ClassReader(stream).accept(node, 0);
            return node;
        }
    }
    private static MethodNode method(ClassNode owner, String name, String descriptor) {
        return owner.methods.stream().filter(m -> m.name.equals(name) && m.desc.equals(descriptor))
                .findFirst().orElseThrow(() -> new AssertionError(owner.name + "." + name + descriptor));
    }
    private static void invocation(MethodNode method, String owner, String name, String descriptor) {
        for (var insn : method.instructions)
            if (insn instanceof MethodInsnNode call && call.owner.equals(owner)
                    && call.name.equals(name) && call.desc.equals(descriptor)) return;
        fail("Missing call to " + owner + "." + name + descriptor + " in " + method.name);
    }
}
