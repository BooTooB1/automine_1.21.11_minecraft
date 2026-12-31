package automine;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Hand;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Bot {
    public boolean running;
    private boolean selling;
    private KeyBinding held;
    private BlockPos target;
    private long lastFrame, lastRender;
    private int useTicks;
    private final Map<BlockPos, Integer> used = new HashMap<>(); // недавно нажатые ПКМ
    private int sellTimer, payTimer, sellTicks;
    private final Set<Integer> clicked = new HashSet<>();

    public void toggle(MinecraftClient mc) {
        running = !running;
        if (running) mc.options.pauseOnLostFocus = false; // не ставить паузу при сворачивании
        if (!running) release(mc);
        target = null;
        used.clear();
        sellTimer = payTimer = 0;
        selling = false;
        msg(mc, running ? "AutoMine: включён" : "AutoMine: выключен");
    }

    public static void msg(MinecraftClient mc, String s) {
        if (mc.player != null) mc.player.sendMessage(Text.literal(s), false);
    }

    public void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) { running = false; return; }
        if (!running) return;
        if (!mc.player.isAlive()) { toggle(mc); return; }
        Config c = AutoMineClient.config;

        if (selling) { sellTick(mc, c); return; }
        if (c.autoSell && ++sellTimer >= Math.max(1, c.sellMinutes) * 1200) { startSell(mc, c); return; }
        if (c.autoPay && ++payTimer >= Math.max(1, c.payMinutes) * 1200) { payTimer = 0; pay(mc); }
        boolean chat = mc.currentScreen instanceof ChatScreen;
        if (mc.currentScreen != null && !chat) { release(mc); return; }
        // свёрнутое окно может не отрисовываться: тогда поворачиваемся по тикам
        if (System.nanoTime() - lastRender > 100_000_000L) frame(mc);
        mine(mc, c);
    }

    private void mine(MinecraftClient mc, Config c) {
        used.replaceAll((p, t) -> t - 1);
        used.values().removeIf(t -> t <= 0);
        // держимся за один блок, пока он подходит, чтобы прицел не дёргался
        if (target == null || !valid(mc, c, target)) {
            target = find(mc, c);
            useTicks = 0;
        }
        if (target == null) { release(mc); return; }

        boolean aimed = mc.crosshairTarget instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK && matches(mc, c, hit.getBlockPos());
        if (!aimed) { release(mc); return; }

        if (mc.currentScreen instanceof ChatScreen) {
            // при открытом чате игра не обрабатывает кнопки, действуем напрямую
            release(mc);
            BlockHitResult hit = (BlockHitResult) mc.crosshairTarget;
            if (!c.useRight) {
                if (mc.interactionManager.updateBlockBreakingProgress(hit.getBlockPos(), hit.getSide()))
                    mc.player.swingHand(Hand.MAIN_HAND);
            } else {
                if (useTicks % 4 == 0) mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                if (++useTicks >= 10) { used.put(target, 100); target = null; }
            }
            return;
        }

        KeyBinding key = c.useRight ? mc.options.useKey : mc.options.attackKey;
        if (held != key) release(mc);
        key.setPressed(true);
        held = key;
        // ПКМ: через полсекунды переходим к следующему блоку
        if (c.useRight && ++useTicks >= 10) {
            used.put(target, 100);
            target = null;
            release(mc);
        }
    }

    /** Вызывается каждый кадр: плавный поворот с замедлением у цели */
    public void rendered(MinecraftClient mc) {
        lastRender = System.nanoTime();
        frame(mc);
    }

    public void frame(MinecraftClient mc) {
        long now = System.nanoTime();
        float dt = Math.min((now - lastFrame) / 1e9f, 0.05f);
        lastFrame = now;
        if (!running || selling || target == null || mc.player == null
                || (mc.currentScreen != null && !(mc.currentScreen instanceof ChatScreen))) return;

        int speed = MathHelper.clamp(AutoMineClient.config.turnSpeed, 1, 20);
        Vec3d d = Vec3d.ofCenter(target).subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        float k = 1f - (float) Math.exp(-speed * dt);
        float max = speed * 45f * dt; // предел градусов за кадр
        float dy = MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.getYaw()) * k, -max, max);
        float dp = MathHelper.clamp((pitch - mc.player.getPitch()) * k, -max, max);
        mc.player.setYaw(mc.player.getYaw() + dy);
        mc.player.setPitch(mc.player.getPitch() + dp);
    }

    private boolean valid(MinecraftClient mc, Config c, BlockPos p) {
        Vec3d eye = mc.player.getEyePos();
        double reach = mc.player.getBlockInteractionRange();
        if (c.useRight && used.containsKey(p)) return false;
        if (eye.squaredDistanceTo(Vec3d.ofCenter(p)) > reach * reach || !matches(mc, c, p)) return false;
        return mc.world.raycast(new RaycastContext(eye, Vec3d.ofCenter(p), RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player)).getBlockPos().equals(p);
    }

    private boolean matches(MinecraftClient mc, Config c, BlockPos p) {
        if (c.pos1 == null || c.pos2 == null) return false;
        int[] v = {p.getX(), p.getY(), p.getZ()};
        for (int i = 0; i < 3; i++)
            if (v[i] < Math.min(c.pos1[i], c.pos2[i]) || v[i] > Math.max(c.pos1[i], c.pos2[i])) return false;
        String id = Registries.BLOCK.getId(mc.world.getBlockState(p).getBlock()).toString();
        return Config.contains(c.blocks, id);
    }

    /** Ближайший видимый подходящий блок на расстоянии руки */
    private BlockPos find(MinecraftClient mc, Config c) {
        Vec3d eye = mc.player.getEyePos();
        BlockPos center = BlockPos.ofFloored(eye), best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.iterate(center.add(-5, -5, -5), center.add(5, 5, 5))) {
            double dist = eye.squaredDistanceTo(Vec3d.ofCenter(p));
            if (dist < bestDist && valid(mc, c, p)) { best = p.toImmutable(); bestDist = dist; }
        }
        return best;
    }

    private void release(MinecraftClient mc) {
        if (held != null) { held.setPressed(false); held = null; }
    }

    private void startSell(MinecraftClient mc, Config c) {
        sellTimer = 0;
        if (c.sellCommand.isBlank() || c.sellItems.isBlank()) return;
        release(mc);
        selling = true;
        sellTicks = 0;
        clicked.clear();
        mc.player.networkHandler.sendChatCommand(c.sellCommand.replaceFirst("^/", ""));
    }

    private void sellTick(MinecraftClient mc, Config c) {
        sellTicks++;
        if (!(mc.currentScreen instanceof HandledScreen<?> screen)) {
            if (sellTicks > 100) { selling = false; msg(mc, "AutoMine: меню скупщика не открылось"); }
            return;
        }
        if (sellTicks < 20 || sellTicks % 8 != 0) return; // пауза между кликами
        for (Slot slot : screen.getScreenHandler().slots) {
            boolean own = slot.inventory == mc.player.getInventory();
            if (own != c.clickInventory || clicked.contains(slot.id) || slot.getStack().isEmpty()) continue;
            if (!Config.contains(c.sellItems, Registries.ITEM.getId(slot.getStack().getItem()).toString())) continue;
            clicked.add(slot.id);
            mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slot.id, 1,
                    SlotActionType.PICKUP, mc.player); // 1 = ПКМ
            return;
        }
        mc.player.closeHandledScreen();
        selling = false;
    }

    public void pay(MinecraftClient mc) {
        Config c = AutoMineClient.config;
        if (mc.player == null || !c.nick.matches("[A-Za-z0-9_]{3,16}") || c.amount <= 0) {
            msg(mc, "AutoMine: укажи ник и сумму");
            return;
        }
        String cmd = c.payCommand.replace("{nick}", c.nick).replace("{amount}", Long.toString(c.amount));
        msg(mc, "AutoMine: выполняю /" + cmd);
        mc.player.networkHandler.sendChatCommand(cmd);
    }
}
