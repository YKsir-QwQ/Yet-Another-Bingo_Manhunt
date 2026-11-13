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
    void yaclHookMatchesBingoAndKeepsItsBuilder() throws IOException {
        ClassNode integration = read("me/jfenn/bingo/client/integrations/YetAnotherConfigLibIntegrationImpl");
        MethodNode build = integration.methods.stream().filter(m -> m.name.equals("buildConfigScreen")).findFirst().orElseThrow();
        long calls = 0, categories = 0;
        for (AbstractInsnNode instruction : build.instructions) if (instruction instanceof MethodInsnNode method) {
            if (method.owner.equals("dev/isxander/yacl3/api/YetAnotherConfigLib$Builder") && method.name.equals("build")) calls++;
            if (method.owner.equals("dev/isxander/yacl3/api/YetAnotherConfigLib$Builder") && method.name.equals("category")) categories++;
        }
        assertEquals(1, calls, "The YACL redirect must match exactly one build call");
        assertTrue(categories > 0, "Original Bingo categories must exist");
        ClassNode mixin = read("dev/yksir/bingomanhunt/mixin/YaclIntegrationMixin");
        MethodNode handler = mixin.methods.stream().filter(m -> m.name.equals("manhunt$category")).findFirst().orElseThrow();
        long appended = 0;
        for (AbstractInsnNode instruction : handler.instructions) if (instruction instanceof MethodInsnNode method) {
            assertFalse(method.name.equals("createBuilder"), "The original YACL builder must not be replaced");
            if (method.name.equals("category") && method.owner.equals("dev/isxander/yacl3/api/YetAnotherConfigLib$Builder")) appended++;
        }
        assertEquals(3, appended, "Append Manhunt, hunter and prey categories to the original builder");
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
