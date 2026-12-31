package automine;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.util.function.Consumer;

public class MenuScreen extends Screen {
    private final Config c = AutoMineClient.config;
    private int x, y;

    public MenuScreen() { super(Text.literal("AutoMine")); }

    @Override
    protected void init() {
        x = width / 2 - 160;
        y = height / 2 - 110;
        field(10, 36, 230, c.blocks, s -> c.blocks = s);
        field(245, 36, 65, Integer.toString(c.turnSpeed), s -> c.turnSpeed = (int) number(s, 8));
        field(10, 72, 145, c.sellCommand, s -> c.sellCommand = s);
        field(165, 72, 145, c.sellItems, s -> c.sellItems = s);
        field(10, 108, 145, c.nick, s -> c.nick = s.trim());
        field(165, 108, 145, Long.toString(c.amount), s -> c.amount = number(s, 0));
        field(10, 144, 145, Integer.toString(c.sellMinutes), s -> c.sellMinutes = (int) number(s, 5));
        field(165, 144, 145, Integer.toString(c.payMinutes), s -> c.payMinutes = (int) number(s, 30));

        button(10, 166, 98, () -> "Автопродажа: " + onOff(c.autoSell), () -> c.autoSell = !c.autoSell);
        button(111, 166, 98, () -> "ПКМ: " + (c.clickInventory ? "инвентарь" : "меню"),
                () -> c.clickInventory = !c.clickInventory);
        button(212, 166, 98, () -> "Автоперевод: " + onOff(c.autoPay), () -> c.autoPay = !c.autoPay);
        button(10, 190, 98, () -> AutoMineClient.bot.running ? "§cСтоп" : "§aСтарт",
                () -> { close(); AutoMineClient.bot.toggle(client); });
        button(111, 190, 98, () -> "Зажимать: " + (c.useRight ? "ПКМ" : "ЛКМ"),
                () -> c.useRight = !c.useRight);
        button(212, 190, 98, () -> "Перевести",
                () -> { close(); AutoMineClient.bot.pay(client); });
    }

    private static String onOff(boolean b) { return b ? "§aвкл" : "§7выкл"; }

    private static long number(String s, long def) {
        try { return Long.parseLong(s.trim()); } catch (NumberFormatException e) { return def; }
    }

    private void field(int dx, int dy, int w, String value, Consumer<String> save) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x + dx, y + dy, w, 18, Text.empty());
        f.setMaxLength(500);
        f.setText(value);
        f.setChangedListener(save);
        addDrawableChild(f);
    }

    private void button(int dx, int dy, int w, java.util.function.Supplier<String> label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label.get()), b -> {
            action.run();
            b.setMessage(Text.literal(label.get()));
        }).dimensions(x + dx, y + dy, w, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        ctx.fill(x, y, x + 320, y + 220, 0xE0151822);
        ctx.fill(x, y, x + 320, y + 20, 0xFF6C4CE0);
        ctx.drawCenteredTextWithShadow(textRenderer, "⛏ AutoMine", x + 160, y + 6, 0xFFFFFFFF);
        label(ctx, "Блоки через запятую (B)", 10, 26);
        label(ctx, "Поворот 1-20", 245, 26);
        label(ctx, "Команда скупщика", 10, 62);
        label(ctx, "Что продавать", 165, 62);
        label(ctx, "Мой ник", 10, 98);
        label(ctx, "Сумма перевода", 165, 98);
        label(ctx, "Продажа, мин", 10, 134);
        label(ctx, "Перевод, мин", 165, 134);
        String zone = c.pos1 != null && c.pos2 != null ? "Зона задана" : "Зона: клавиши [ и ]";
        ctx.drawCenteredTextWithShadow(textRenderer, zone, x + 160, y + 211, 0xFFAAAAAA);
    }

    private void label(DrawContext ctx, String s, int dx, int dy) {
        ctx.drawTextWithShadow(textRenderer, s, x + dx, y + dy, 0xFFCCCCDD);
    }

    @Override
    public void close() {
        c.save();
        client.setScreen(null);
    }

    @Override
    public boolean shouldPause() { return false; }
}
