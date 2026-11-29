package com.example.simpleaura;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "simpleaura", name = "Simple KillAura", version = "1.0",
        clientSideOnly = true, acceptableRemoteVersions = "*")
public class SimpleAura {

    /** Tam danh (block). Nen de tu 3.0 den 5.0. */
    private static final double RANGE = 4.0;

    private final KeyBinding toggleKey =
            new KeyBinding("Bat/tat KillAura", Keyboard.KEY_K, "Simple KillAura");

    private boolean enabled = false;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(toggleKey);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (!toggleKey.isPressed()) {
            return;
        }
        enabled = !enabled;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null) {
            mc.player.sendStatusMessage(
                    new TextComponentString("KillAura: " + (enabled ? "BAT" : "TAT")), true);
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !enabled) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null || mc.playerController == null) {
            return;
        }
        // Khong danh khi dang mo giao dien hoac da chet (van danh khi an/uong/do khien)
        if (mc.currentScreen != null || !mc.player.isEntityAlive()
                || mc.player.isSpectator()) {
            return;
        }
        // Cho thanh hoi chieu day de gay du sat thuong
        if (mc.player.getCooledAttackStrength(0.0F) < 1.0F) {
            return;
        }

        EntityLivingBase target = findTarget(mc);
        if (target != null) {
            mc.playerController.attackEntity(mc.player, target);
            mc.player.swingArm(EnumHand.MAIN_HAND);
        }
    }

    private EntityLivingBase findTarget(Minecraft mc) {
        EntityLivingBase best = null;
        double bestDistance = RANGE;

        for (Entity entity : mc.world.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || !isHostile(entity)) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            double distance = mc.player.getDistance(living);
            if (living.isEntityAlive() && distance <= bestDistance
                    && mc.player.canEntityBeSeen(living)) {
                best = living;
                bestDistance = distance;
            }
        }
        return best;
    }

    private boolean isHostile(Entity entity) {
        if (entity instanceof EntityPlayer) {
            return false;
        }
        // Quai trung lap: danh vao se choc gian ca bay
        if (entity instanceof EntityPigZombie || entity instanceof EntityEnderman) {
            return false;
        }
        // Bo qua thu da thuan hoa
        if (entity instanceof IEntityOwnable && ((IEntityOwnable) entity).getOwnerId() != null) {
            return false;
        }
        return entity instanceof IMob
                || entity.isCreatureType(EnumCreatureType.MONSTER, false);
    }
}
