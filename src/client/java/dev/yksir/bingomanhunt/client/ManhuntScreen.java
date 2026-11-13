package dev.yksir.bingomanhunt.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;

public final class ManhuntScreen extends Screen {
    private final Screen parent;
    private final boolean targets;
    private int targetPage;
    private int hunterDifficulty, preyDifficulty;
    private static final List<String> DIFFICULTIES = List.of("easy", "medium", "hard", "extreme", "impossible");
    public ManhuntScreen(Screen parent, boolean targets) {
        super(Component.translatable(targets ? "bingo_manhunt.select" : "bingo_manhunt.lobby"));
        this.parent = parent; this.targets = targets;
    }
    @Override protected void init() {
        int x = width / 2 - 110, y = 48;
        if (targets) {
            var view = ManhuntClient.view;
            if (view != null) {
                int count = view.targets().size();
                int capacity = Math.max(1, (height - 120) / 24);
                targetPage = Math.min(targetPage, Math.max(0, (count - 1) / capacity));
                for (var target : view.targets().subList(Math.min(targetPage * capacity, count), Math.min((targetPage + 1) * capacity, count))) {
                    addRenderableWidget(Button.builder(Component.literal(target.name() + (target.online() ? "" : " · 离线")), b -> {
                        ManhuntClient.send("select", "target", target.id()); onClose();
                    }).bounds(x, y, 220, 20).build()); y += 24;
                }
                if (targetPage > 0) addRenderableWidget(Button.builder(Component.literal("上一页"), b -> { targetPage--; rebuildWidgets(); }).bounds(x, height - 62, 100, 20).build());
                if ((targetPage + 1) * capacity < count) addRenderableWidget(Button.builder(Component.literal("下一页"), b -> { targetPage++; rebuildWidgets(); }).bounds(x + 120, height - 62, 100, 20).build());
            }
        } else {
            addRenderableWidget(Button.builder(Component.literal("加入猎人（红队）"), b -> ManhuntClient.send("join", "role", "hunter")).bounds(x, y, 220, 20).build()); y += 24;
            addRenderableWidget(Button.builder(Component.literal("加入猎物（蓝队）"), b -> ManhuntClient.send("join", "role", "prey")).bounds(x, y, 220, 20).build()); y += 24;
            addRenderableWidget(Button.builder(Component.literal("猎人难度：点击切换"), b -> {
                String d = DIFFICULTIES.get(hunterDifficulty++ % DIFFICULTIES.size());
                ManhuntClient.command("manhunt difficulty hunter " + d); b.setMessage(Component.literal("猎人难度：" + d));
            }).bounds(x, y, 220, 20).build()); y += 24;
            addRenderableWidget(Button.builder(Component.literal("猎物难度：点击切换"), b -> {
                String d = DIFFICULTIES.get(preyDifficulty++ % DIFFICULTIES.size());
                ManhuntClient.command("manhunt difficulty prey " + d); b.setMessage(Component.literal("猎物难度：" + d));
            }).bounds(x, y, 220, 20).build()); y += 24;
            addRenderableWidget(Button.builder(Component.literal("准备 / 取消准备"), b -> { ManhuntClient.command("ready"); onClose(); }).bounds(x, y, 220, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x, height - 32, 220, 20).build());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.text(minecraft.font, title, (width - minecraft.font.width(title)) / 2, 20, 0xffffffff, true);
    }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
