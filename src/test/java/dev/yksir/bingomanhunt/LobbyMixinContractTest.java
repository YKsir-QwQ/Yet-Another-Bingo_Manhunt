package dev.yksir.bingomanhunt;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;

/** Checks actual packaged Bingo bytecode, without initializing a Minecraft world. */
final class LobbyMixinContractTest {
    private static final String ARGS = "Lorg/spongepowered/asm/mixin/injection/invoke/arg/Args;";
    @Test void matchOptionsExposeHuntRulesWithoutTheSingleCardModePanel() throws IOException {
        ClassNode page = read("dev/yksir/bingomanhunt/LobbyNativePages$MatchOptions");
        var keys = new java.util.HashSet<String>();
        for (MethodNode method : page.methods) for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call)
                assertFalse(List.of("registerGameModes", "registerWinCondition", "registerSpawnKit",
                        "registerSpawnDistance", "registerStalemateBehavior", "registerEndGameWhen").contains(call.name));
            if (instruction instanceof LdcInsnNode literal && literal.cst instanceof String key) keys.add(key);
        }
        assertTrue(keys.containsAll(List.of("sealSingle", "sealLines", "sealSeconds", "fullSealSeconds")));
        ClassNode modes = read("dev/yksir/bingomanhunt/LobbyFeatures");
        for (MethodNode method : modes.methods) if (method.name.startsWith("special") || method.name.startsWith("lambda$special"))
            for (AbstractInsnNode instruction : method.instructions)
                if (instruction instanceof LdcInsnNode literal && literal.cst instanceof String key) keys.add(key);
        assertTrue(keys.containsAll(List.of("lobby.special", "hardcore", "dizzy")));
        assertEquals(List.of("INVENTORY", "HIDDEN", "CONSUME"),
                java.util.Arrays.stream(HuntCardMode.values()).map(Enum::name).toList());
    }
    @Test void goalEntriesRouteDirectlyToFactionConfiguration() throws IOException {
        ClassNode entry = read("dev/yksir/bingomanhunt/LobbyNativePages");
        boolean opensFaction = false;
        for (MethodNode method : entry.methods) for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals("dev/yksir/bingomanhunt/ManhuntRuntime")) {
                assertNotEquals("beginGoal", call.name, "A goal click must not open a second goal-only page");
                if (call.name.equals("openOptions") && call.desc.equals("(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)V")) opensFaction = true;
            }
        }
        assertTrue(opensFaction, "Both generated role callbacks must use the faction settings entry");
        assertTrue(read("dev/yksir/bingomanhunt/LobbyNativePages").methods.stream().noneMatch(method -> method.name.equals("goal")));
    }
    @Test
    void lobbyArgumentInjectorsMatchBingoBinary() throws IOException {
        for (String name : List.of("LobbyGameModesMixin")) {
            ClassNode mixin = read("dev/yksir/bingomanhunt/mixin/" + name);
            AnnotationNode definition = annotation(mixin.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
            if (definition == null) definition = annotation(mixin.visibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
            assertNotNull(definition, name);
            List<?> targets = (List<?>) value(definition, "targets");
            ClassNode bingo = read(targets.getFirst().toString().replace('.', '/'));
            int checked = 0;
            for (MethodNode handler : mixin.methods) {
                AnnotationNode injection = annotation(handler.visibleAnnotations, "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;");
                if (injection == null) injection = annotation(handler.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;");
                if (injection == null) continue;
                List<?> methods = (List<?>) value(injection, "method");
                for (Object target : methods) {
                    MethodNode method = bingo.methods.stream().filter(m -> m.name.equals(target)).findFirst().orElseThrow();
                    String allArguments = "(" + ARGS + method.desc.substring(1);
                    assertTrue(handler.desc.equals("(" + ARGS + ")V") || handler.desc.equals(allArguments),
                            name + "." + handler.name + " requires exact target parameters; @Coerce is unsupported by ModifyArgs");
                    Object location = value(injection, "at");
                    List<?> locations = location instanceof List<?> list ? list : List.of(location);
                    for (Object item : locations) {
                        String invoked = (String) value((AnnotationNode) item, "target");
                        boolean present = false;
                        for (AbstractInsnNode instruction : method.instructions) {
                            if (instruction instanceof MethodInsnNode call && invoked.equals("L" + call.owner + ";" + call.name + call.desc)) present = true;
                        }
                        assertTrue(present, "Missing Bingo call site for " + name + ": " + invoked);
                    }
                    checked++;
                }
            }
            assertTrue(checked > 0, "No argument injection checked for " + name);
        }
    }
    @Test
    void addonConfigDoesNotCallOriginalBingoConfigBuilder() throws IOException {
        ClassNode config = read("dev/yksir/bingomanhunt/client/ManhuntYaclConfig");
        long categories = 0;
        for (MethodNode handler : config.methods) for (AbstractInsnNode instruction : handler.instructions) {
            if (instruction instanceof MethodInsnNode method) {
                assertFalse(method.owner.startsWith("me/jfenn/bingo/client"), "Add-on must not duplicate upstream settings");
                if (method.name.equals("category") && method.owner.equals("dev/isxander/yacl3/api/YetAnotherConfigLib$Builder")) categories++;
            }
        }
        assertEquals(3, categories, "Only add-on rules and the two independent faction categories");
    }
    private static ClassNode read(String name) throws IOException {
        try (var stream = LobbyMixinContractTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(stream, "Missing class bytes: " + name);
            ClassNode node = new ClassNode(); new ClassReader(stream).accept(node, 0); return node;
        }
    }
    private static AnnotationNode annotation(List<AnnotationNode> nodes, String descriptor) {
        return nodes == null ? null : nodes.stream().filter(a -> a.desc.equals(descriptor)).findFirst().orElse(null);
    }
    private static Object value(AnnotationNode node, String key) {
        for (int i = 0; i < node.values.size(); i += 2) if (key.equals(node.values.get(i))) return node.values.get(i + 1);
        throw new IllegalArgumentException("Missing annotation value " + key);
    }
}
