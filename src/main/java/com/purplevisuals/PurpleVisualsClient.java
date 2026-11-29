package com.purplevisuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.hit.EntityHitResult;

import java.util.ArrayList;
import java.util.List;

public class PurpleVisualsClient implements ClientModInitializer {

    /** true, когда надета полная алмазная броня и в инвентаре есть алмазные меч, топор, кирка и лопата */
    public static volatile boolean setComplete = false;

    private static final Item[] ARMOR = { Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS };
    private static final Item[] TOOLS = { Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_PICKAXE, Items.DIAMOND_SHOVEL };

    // ---- цвета прицела (ARGB) ----
    private static final int C_REACH      = 0xFFD28CFF; // цель в зоне досягаемости: яркий фиолетовый
    private static final int C_REACH_CRIT = 0xFFA03CFF; // цель в зоне и крит доступен: насыщенный фиолетовый (пульсирует)
    private static final int C_CRIT_FAR   = 0xFF5A2A96; // крит доступен, но цели нет: тёмно-фиолетовый (не совсем тёмный)
    private static final int C_RING       = 0xFFC37DFF;
    private static final int C_RING_TRACK = 0x903C1E64;

    /** форма прицела, как на присланной картинке (15x15) */
    private static final List<int[]> CROSS = buildCross();

    private static List<int[]> buildCross() {
        List<int[]> l = new ArrayList<>();
        l.add(new int[]{7, 7});
        for (int i : new int[]{0, 1, 2, 12, 13, 14}) { l.add(new int[]{7, i}); l.add(new int[]{i, 7}); }
        int[][] corners = {{3, 3}, {11, 3}, {3, 11}, {11, 11}};
        for (int[] c : corners) {
            int sx = c[0] == 3 ? 1 : -1, sy = c[1] == 3 ? 1 : -1;
            l.add(new int[]{c[0], c[1]});
            l.add(new int[]{c[0] + sx, c[1]}); l.add(new int[]{c[0] + 2 * sx, c[1]});
            l.add(new int[]{c[0], c[1] + sy}); l.add(new int[]{c[0], c[1] + 2 * sy});
        }
        return l;
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(PurpleVisualsClient::updateSet);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.of("purplevisuals", "crosshair_overlay"), PurpleVisualsClient::renderHud);
    }

    // ================= полный алмазный сет =================

    private static void updateSet(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) { setComplete = false; return; }
        if (!p.getEquippedStack(EquipmentSlot.HEAD).isOf(ARMOR[0])
         || !p.getEquippedStack(EquipmentSlot.CHEST).isOf(ARMOR[1])
         || !p.getEquippedStack(EquipmentSlot.LEGS).isOf(ARMOR[2])
         || !p.getEquippedStack(EquipmentSlot.FEET).isOf(ARMOR[3])) { setComplete = false; return; }
        boolean[] found = new boolean[TOOLS.length];
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            for (int t = 0; t < TOOLS.length; t++) if (s.isOf(TOOLS[t])) found[t] = true;
        }
        boolean all = true;
        for (boolean b : found) all &= b;
        setComplete = all;
    }

    public static boolean isSetItem(ItemStack s) {
        for (Item i : ARMOR) if (s.isOf(i)) return true;
        for (Item i : TOOLS) if (s.isOf(i)) return true;
        return false;
    }

    // ================= прицел и кружок кулдауна =================

    private static boolean isWeapon(ItemStack s) {
        return s.isIn(ItemTags.SWORDS) || s.isIn(ItemTags.AXES) || s.isOf(Items.MACE);
    }

    private static void renderHud(DrawContext ctx, net.minecraft.client.render.RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.options.hudHidden || mc.currentScreen != null) return;
        if (!mc.options.getPerspective().isFirstPerson()) return;
        if (!isWeapon(p.getMainHandStack())) return; // только меч, топор, булава

        float progress = p.getAttackCooldownProgress(0.0f);
        boolean ready = progress >= 1.0f;
        boolean inReach = mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity;
        // условия критического удара из ванильной игры
        boolean falling = p.fallDistance > 0 && !p.isOnGround() && !p.isClimbing() && !p.isTouchingWater()
                && !p.hasStatusEffect(StatusEffects.BLINDNESS) && !p.hasVehicle() && !p.isSprinting();
        boolean critReady = ready && falling;

        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        int x0 = (w - 15) / 2, y0 = (h - 15) / 2;

        int color = 0;
        if (inReach && critReady) {
            double pulse = 0.75 + 0.25 * Math.sin(System.currentTimeMillis() / 120.0);
            int r = (int) (((C_REACH_CRIT >> 16) & 255) * pulse + 255 * (1 - pulse) * 0.25);
            int g = (int) (((C_REACH_CRIT >> 8) & 255) * pulse + 255 * (1 - pulse) * 0.25);
            int b = (int) ((C_REACH_CRIT & 255));
            color = 0xFF000000 | (Math.min(r, 255) << 16) | (Math.min(g, 255) << 8) | b;
        } else if (inReach) color = C_REACH;
        else if (critReady) color = C_CRIT_FAR;

        if (color != 0) {
            for (int[] px : CROSS) ctx.fill(x0 + px[0], y0 + px[1], x0 + px[0] + 1, y0 + px[1] + 1, color);
        }

        // кружок рядом с прицелом: заполняется, пока идёт кулдаун, и исчезает, когда удар (крит) готов
        if (!ready) drawRing(ctx, w / 2 + 19, h / 2, 5, progress);
    }

    private static void drawRing(DrawContext ctx, int cx, int cy, int r, float progress) {
        int n = 36;
        int filled = Math.round(progress * n);
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + 2 * Math.PI * i / n;
            int x = cx + (int) Math.round(Math.cos(a) * r);
            int y = cy + (int) Math.round(Math.sin(a) * r);
            ctx.fill(x, y, x + 1, y + 1, i < filled ? C_RING : C_RING_TRACK);
        }
    }
}
