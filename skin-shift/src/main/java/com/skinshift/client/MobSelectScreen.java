package com.skinshift.client;

import java.util.List;

import com.skinshift.MobCatalog;
import com.skinshift.SelectPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

/** Y'ye basili tutunca acilan canli secme menusu (sayfali dugme listesi). */
public class MobSelectScreen extends Screen {
    private final List<EntityType<?>> list;
    private int page = 0;
    private int perPage = 1;

    public MobSelectScreen() {
        super(Component.literal("Skin Shift"));
        this.list = MobCatalog.sortedTypes();
    }

    @Override
    protected void init() {
        int bw = 112;
        int bh = 20;
        int gap = 4;
        int cols = Math.max(1, Math.min(4, (this.width - 20) / (bw + gap)));
        int rows = Math.max(2, Math.min(9, (this.height - 70) / (bh + gap)));
        perPage = cols * rows;
        int pages = Math.max(1, (list.size() + perPage - 1) / perPage);
        if (page >= pages) page = pages - 1;

        int totalW = cols * bw + (cols - 1) * gap;
        int x0 = (this.width - totalW) / 2;
        int y0 = 20;
        int start = page * perPage;

        for (int i = 0; i < perPage && start + i < list.size(); i++) {
            EntityType<?> type = list.get(start + i);
            int cx = i % cols;
            int cy = i / cols;
            this.addRenderableWidget(
                    Button.builder(type.getDescription(), b -> choose(type))
                            .bounds(x0 + cx * (bw + gap), y0 + cy * (bh + gap), bw, bh)
                            .build());
        }

        int by = y0 + rows * (bh + gap) + 6;
        int mid = this.width / 2;

        Button prev = Button.builder(Component.literal("<"), b -> {
            page--;
            this.rebuildWidgets();
        }).bounds(mid - 150, by, 40, bh).build();
        prev.active = page > 0;
        this.addRenderableWidget(prev);

        Button label = Button.builder(Component.literal("Sayfa " + (page + 1) + " / " + pages), b -> {})
                .bounds(mid - 105, by, 90, bh).build();
        label.active = false;
        this.addRenderableWidget(label);

        Button next = Button.builder(Component.literal(">"), b -> {
            page++;
            this.rebuildWidgets();
        }).bounds(mid - 10, by, 40, bh).build();
        next.active = page < pages - 1;
        this.addRenderableWidget(next);

        this.addRenderableWidget(
                Button.builder(Component.literal("Normale dön"), b -> choose(null))
                        .bounds(mid + 40, by, 110, bh).build());
    }

    private void choose(EntityType<?> type) {
        String id = type == null ? "" : MobCatalog.idOf(type);
        ClientPlayNetworking.send(new SelectPayload(id));
        this.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
