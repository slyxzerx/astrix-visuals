package com.astrix;

import com.astrix.mixin.SessionAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.session.Session;
import net.minecraft.text.Text;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/** Nickname for offline play; licensed servers keep asking for the real account. */
public class AccountScreen extends Screen {
    private static Session original;
    private final Screen parent;
    private TextFieldWidget name;

    public AccountScreen(Screen parent) {
        super(Text.literal("Аккаунты"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (original == null) original = client.getSession();
        int x = width / 2 - 100, y = height / 2 - 30;
        name = new TextFieldWidget(textRenderer, x, y, 200, 20, Text.literal("Ник"));
        name.setMaxLength(16);
        name.setText(client.getSession().getUsername());
        addDrawableChild(name);
        addDrawableChild(ButtonWidget.builder(Text.literal("Использовать ник (офлайн)"), b -> {
            String wanted = name.getText().trim();
            if (!wanted.matches("[A-Za-z0-9_]{3,16}")) return;
            UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + wanted).getBytes(StandardCharsets.UTF_8));
            use(new Session(wanted, id, "0", Optional.empty(), Optional.empty(), Session.AccountType.LEGACY));
        }).dimensions(x, y + 26, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Вернуть мой аккаунт"), b -> use(original))
                .dimensions(x, y + 50, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), b -> close()).dimensions(x, y + 74, 200, 20).build());
    }

    private void use(Session session) {
        ((SessionAccessor) client).astrix$setSession(session);
        name.setText(session.getUsername());
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        MainMenu.background(c, width, height);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
