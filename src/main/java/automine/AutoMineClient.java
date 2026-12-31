package automine;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

public class AutoMineClient implements ClientModInitializer {
    public static Config config;
    public static final Bot bot = new Bot();

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.automine." + name, InputUtil.Type.KEYSYM, code, KeyBinding.Category.MISC));
    }

    @Override
    public void onInitializeClient() {
        config = Config.load();
        KeyBinding menu = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        KeyBinding toggle = key("toggle", GLFW.GLFW_KEY_R);
        KeyBinding add = key("block", GLFW.GLFW_KEY_B);
        KeyBinding p1 = key("pos1", GLFW.GLFW_KEY_LEFT_BRACKET);
        KeyBinding p2 = key("pos2", GLFW.GLFW_KEY_RIGHT_BRACKET);

        HudElementRegistry.addLast(Identifier.of("automine", "turn"),
                (ctx, counter) -> bot.rendered(MinecraftClient.getInstance()));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) mc.setScreen(new MenuScreen());
            while (toggle.wasPressed()) bot.toggle(mc);
            while (add.wasPressed()) toggleBlock(mc);
            while (p1.wasPressed()) setPos(mc, true);
            while (p2.wasPressed()) setPos(mc, false);
            bot.tick(mc);
        });
    }

    private static BlockPos looking(MinecraftClient mc) {
        return mc.crosshairTarget instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK
                ? h.getBlockPos() : null;
    }

    private static void toggleBlock(MinecraftClient mc) {
        BlockPos p = looking(mc);
        if (p == null || mc.world == null) return;
        String id = Registries.BLOCK.getId(mc.world.getBlockState(p).getBlock()).toString();
        StringBuilder out = new StringBuilder();
        boolean removed = false;
        for (String s : config.blocks.split(",")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            if (Config.contains(s, id)) removed = true;
            else out.append(out.isEmpty() ? "" : ",").append(s);
        }
        if (!removed) out.append(out.isEmpty() ? "" : ",").append(id);
        config.blocks = out.toString();
        config.save();
        Bot.msg(mc, (removed ? "Убран блок " : "Добавлен блок ") + id);
    }

    private static void setPos(MinecraftClient mc, boolean first) {
        BlockPos p = looking(mc);
        if (p == null) return;
        int[] v = {p.getX(), p.getY(), p.getZ()};
        if (first) config.pos1 = v; else config.pos2 = v;
        config.save();
        Bot.msg(mc, "Точка " + (first ? 1 : 2) + ": " + p.toShortString());
    }
}
